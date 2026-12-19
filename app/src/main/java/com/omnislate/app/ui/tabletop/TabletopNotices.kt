package com.omnislate.app.ui.tabletop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.ArenaStatusPill
import com.omnislate.app.ui.theme.ArenaCrimson
import com.omnislate.app.ui.theme.ArenaCyan
import com.omnislate.app.ui.theme.ArenaEmerald
import com.omnislate.app.ui.theme.ArenaGold
import com.omnislate.app.ui.theme.ArenaOnSurfaceVariantDark
import com.omnislate.app.ui.theme.ArenaSurfaceDark

@Composable
internal fun TabletopAwayNoticeBanner(
    awayPlayers: List<PlayerState>,
    isHostCurrentlyAway: Boolean,
    isGuestPeer: Boolean,
    onOpenPresence: () -> Unit,
    onRequestSync: () -> Unit,
    onDismiss: () -> Unit
) {
    val awaySummary = when {
        awayPlayers.size == 1 && isHostCurrentlyAway ->
            "⏳ ${awayPlayers.first().name} (Host) is away • Syncs on return"
        awayPlayers.size == 1 ->
            "⏳ ${awayPlayers.first().name} is away from screen"
        else ->
            "⏳ ${awayPlayers.joinToString(", ") { it.name }} are away"
    }
    Surface(
        onClick = onOpenPresence,
        shape = RoundedCornerShape(14.dp),
        color = ArenaSurfaceDark.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, ArenaGold.copy(alpha = 0.65f)),
        shadowElevation = 6.dp,
        modifier = Modifier.widthIn(max = 460.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = awaySummary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = ArenaGold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (isGuestPeer) {
                ArenaStatusPill(
                    text = "Sync",
                    color = ArenaCyan,
                    onClick = onRequestSync
                )
            }
            Icon(
                imageVector = ArenaIcons.Close,
                contentDescription = "Dismiss away notice",
                tint = ArenaOnSurfaceVariantDark,
                modifier = Modifier
                    .size(14.dp)
                    .clickable(onClick = onDismiss)
            )
        }
    }
}

@Composable
internal fun TabletopConcedeBanner(
    players: List<PlayerState>,
    concededPlayerIds: Set<String>,
    isGuestPeer: Boolean,
    isMultiplayer: Boolean,
    onReturnToRoomClick: () -> Unit,
    onRematchClick: () -> Unit,
    onExitClick: () -> Unit,
    onHideClick: () -> Unit
) {
    val concededNames = players
        .filter { it.playerId in concededPlayerIds }
        .joinToString(", ") { it.name }
    val remainingWinners = players.filter { it.playerId !in concededPlayerIds }
    val summaryText = if (remainingWinners.size == 1) {
        "🏆 ${remainingWinners.first().name} Wins! ($concededNames conceded)"
    } else {
        "🏳️ $concededNames conceded (${remainingWinners.size} players remaining)"
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ArenaSurfaceDark.copy(alpha = 0.97f),
        border = BorderStroke(1.5.dp, ArenaGold),
        shadowElevation = 12.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = summaryText,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ArenaGold
            )
            if (!isGuestPeer && isMultiplayer) {
                ArenaStatusPill(
                    text = "Return to Room",
                    color = ArenaCyan,
                    onClick = onReturnToRoomClick
                )
            }
            if (!isGuestPeer) {
                ArenaStatusPill(
                    text = "Rematch",
                    color = ArenaEmerald,
                    onClick = onRematchClick
                )
            }
            ArenaStatusPill(
                text = "Exit",
                color = ArenaCrimson,
                onClick = onExitClick
            )
            ArenaStatusPill(
                text = "Hide",
                color = ArenaOnSurfaceVariantDark,
                onClick = onHideClick
            )
        }
    }
}
