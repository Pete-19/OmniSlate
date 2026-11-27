package com.phaseshift.desktop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.phaseshift.app.game.model.CardInstance
import com.phaseshift.app.game.model.GameAction
import com.phaseshift.app.game.model.GameZone
import com.phaseshift.app.game.model.TurnPhase
import com.phaseshift.app.game.model.formatMatchTimer
import java.util.UUID

private val QUICK_CHAT_MESSAGES = listOf(
    "In response!",
    "Resolves",
    "Pass turn",
    "No blocks",
    "Thinking...",
    "Trigger!",
    "Good game!"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopTabletopScreen(controller: DesktopController) {
    val matchState by controller.activeMatch.collectAsState()
    val localSeatId by controller.network.localSeatPlayerId.collectAsState()
    val role by controller.network.role.collectAsState()
    val canUndo by controller.canUndo.collectAsState()
    val elapsed by controller.matchElapsedSeconds.collectAsState()
    val chatMessages by controller.matchChatMessages.collectAsState()

    val state = matchState
    if (state == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("No active match.", color = DesktopColors.Muted)
                Button(onClick = { controller.selectTab(DesktopScreenTab.PLAY) }) {
                    Text("Go to Play")
                }
            }
        }
        return
    }

    val isMultiplayer = role != DesktopRole.SOLO || state.isMultiplayerMatch
    val localPlayer = state.playerById(localSeatId) ?: state.players.first()
    val opponents = state.players.filter { it.playerId != localPlayer.playerId }
    var focusedOpponentId by remember(state.matchId) { mutableStateOf(opponents.firstOrNull()?.playerId) }
    val focusedOpponent = opponents.firstOrNull { it.playerId == focusedOpponentId } ?: opponents.firstOrNull()

    var inspectedCardId by remember(state.matchId) { mutableStateOf<String?>(null) }
    val inspectedCard = state.cards.firstOrNull { it.instanceId == inspectedCardId }

    var sidePanelTab by remember { mutableStateOf("INSPECT") } // INSPECT, CHAT, LOG
    var chatDraft by remember { mutableStateOf("") }

    val localBattlefield = state.cardsInZone(localPlayer.playerId, GameZone.BATTLEFIELD)
    val localHand = state.cardsInZone(localPlayer.playerId, GameZone.HAND)
    val localCommand = state.cardsInZone(localPlayer.playerId, GameZone.COMMAND)
    val localLibrary = state.cardsInZone(localPlayer.playerId, GameZone.LIBRARY)
    val localGraveyard = state.cardsInZone(localPlayer.playerId, GameZone.GRAVEYARD)
    val localExile = state.cardsInZone(localPlayer.playerId, GameZone.EXILE)

    val opponentBattlefield = focusedOpponent?.let { state.cardsInZone(it.playerId, GameZone.BATTLEFIELD) }.orEmpty()
    val canLocalUndo = canUndo && state.canPlayerUndo(localPlayer.playerId, isMultiplayer)

    Row(modifier = Modifier.fillMaxSize().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        // Main Tabletop Play Area
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Bar: Match Timer, Opponents Switcher, Life, Undo, Phase Controls
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = DesktopColors.Surface,
                border = BorderStroke(1.dp, DesktopColors.Outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "T${state.turnNumber} • ${state.currentPhase.label}",
                            fontWeight = FontWeight.ExtraBold,
                            color = DesktopColors.Gold
                        )
                        Text(
                            text = "⏱ ${formatMatchTimer(elapsed)}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            color = DesktopColors.Cyan
                        )
                        opponents.forEach { opp ->
                            val selected = opp.playerId == focusedOpponent?.playerId
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) DesktopColors.Crimson.copy(alpha = 0.2f) else DesktopColors.SurfaceHigh,
                                border = BorderStroke(1.dp, if (selected) DesktopColors.Crimson else DesktopColors.Outline),
                                modifier = Modifier.clickable { focusedOpponentId = opp.playerId }
                            ) {
                                Text(
                                    text = "${opp.name}: ♥${opp.life} (Hand ${state.cardsInZone(opp.playerId, GameZone.HAND).size})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { controller.undoLastAction() },
                            enabled = canLocalUndo
                        ) {
                            Text("Undo (Ctrl+Z)")
                        }
                        Button(
                            onClick = { controller.dispatchAction(GameAction.AdvancePhase(passTurn = false)) },
                            colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.Gold, contentColor = Color(0xFF1C1400))
                        ) {
                            Text("Next Phase", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { controller.dispatchAction(GameAction.AdvancePhase(passTurn = true)) }
                        ) {
                            Text("Pass Turn")
                        }
                    }
                }
            }

            // Opponent Battlefield
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = DesktopColors.Surface.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, DesktopColors.Crimson.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth().weight(0.38f)
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                    Text(
                        text = "${focusedOpponent?.name ?: "Opponent"} Battlefield (${opponentBattlefield.size})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = DesktopColors.Muted
                    )
                    Spacer(Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                        items(opponentBattlefield, key = { it.instanceId }) { card ->
                            DesktopCardTile(
                                card = card,
                                isSelected = card.instanceId == inspectedCardId,
                                onClick = { inspectedCardId = card.instanceId }
                            )
                        }
                    }
                }
            }

            // Live Action Log Ticker (private-draw aware!)
            val latestLog = state.actionLog.lastOrNull()
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = DesktopColors.SurfaceHigh,
                border = BorderStroke(1.dp, DesktopColors.Outline),
                modifier = Modifier.fillMaxWidth().clickable { sidePanelTab = "LOG" }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = latestLog?.let {
                            "${it.actorName}: ${it.visibleMessageFor(localPlayer.playerId)}"
                        } ?: "Match started — click any card to inspect or act on it",
                        fontSize = 11.sp,
                        color = DesktopColors.Cyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Active: ${state.playerById(state.activePlayerId)?.name ?: ""}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = DesktopColors.Gold
                    )
                }
            }

            // Local Battlefield
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = DesktopColors.Surface.copy(alpha = 0.92f),
                border = BorderStroke(1.2.dp, DesktopColors.Gold.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().weight(0.42f)
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${localPlayer.name} Battlefield (${localBattlefield.size})",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = DesktopColors.Gold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { controller.dispatchAction(GameAction.UpdateLife(localPlayer.playerId, -1)) }) { Text("-1", color = DesktopColors.Crimson) }
                            Text("♥ ${localPlayer.life}", fontWeight = FontWeight.ExtraBold, color = Color.White)
                            TextButton(onClick = { controller.dispatchAction(GameAction.UpdateLife(localPlayer.playerId, +1)) }) { Text("+1", color = DesktopColors.Emerald) }
                            OutlinedButton(onClick = { controller.dispatchAction(GameAction.UntapAll(localPlayer.playerId)) }) { Text("Untap All (U)", fontSize = 11.sp) }
                            Button(onClick = { controller.dispatchAction(GameAction.DrawCard(localPlayer.playerId, 1)) }) { Text("Draw (D)", fontSize = 11.sp) }
                            OutlinedButton(onClick = { controller.dispatchAction(GameAction.ShuffleLibrary(localPlayer.playerId)) }) { Text("Shuffle", fontSize = 11.sp) }
                            OutlinedButton(onClick = {
                                controller.dispatchAction(
                                    GameAction.SpawnToken(
                                        instanceId = UUID.randomUUID().toString(),
                                        controllerId = localPlayer.playerId,
                                        name = "Treasure",
                                        typeLine = "Token Artifact — Treasure",
                                        oracleText = "{T}, Sacrifice this artifact: Add one mana of any color."
                                    )
                                )
                            }) { Text("+ Treasure", fontSize = 11.sp) }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                        items(localBattlefield, key = { it.instanceId }) { card ->
                            DesktopCardTile(
                                card = card,
                                isSelected = card.instanceId == inspectedCardId,
                                onClick = {
                                    if (inspectedCardId == card.instanceId) {
                                        controller.dispatchAction(GameAction.TapCard(card.instanceId, !card.isTapped))
                                    } else {
                                        inspectedCardId = card.instanceId
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Local Hand + Zone Counters
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = DesktopColors.SurfaceHigh,
                border = BorderStroke(1.dp, DesktopColors.Outline),
                modifier = Modifier.fillMaxWidth().height(150.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Hand (${localHand.size})  •  Lib ${localLibrary.size}  •  GY ${localGraveyard.size}  •  Exile ${localExile.size}  •  Cmd ${localCommand.size}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = DesktopColors.Muted
                        )
                        if (localCommand.isNotEmpty()) {
                            Text(
                                text = "Click Commander: ${localCommand.first().name}",
                                fontSize = 11.sp,
                                color = DesktopColors.Gold,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { inspectedCardId = localCommand.first().instanceId }
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                        items(localHand, key = { it.instanceId }) { card ->
                            DesktopCardTile(
                                card = card,
                                isSelected = card.instanceId == inspectedCardId,
                                onClick = { inspectedCardId = card.instanceId }
                            )
                        }
                    }
                }
            }
        }

        // Right Inspector / Chat / Action Log Panel
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = DesktopColors.Surface,
            border = BorderStroke(1.dp, DesktopColors.Outline),
            modifier = Modifier.width(320.dp).fillMaxHeight()
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("INSPECT" to "Card", "CHAT" to "Chat (${chatMessages.size})", "LOG" to "Log (${state.actionLog.size})").forEach { (id, label) ->
                        val active = sidePanelTab == id
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) DesktopColors.Cyan.copy(alpha = 0.22f) else DesktopColors.SurfaceHigh,
                            border = BorderStroke(1.dp, if (active) DesktopColors.Cyan else DesktopColors.Outline),
                            modifier = Modifier.weight(1f).clickable { sidePanelTab = id }
                        ) {
                            Box(Modifier.padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                                Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (active) DesktopColors.Cyan else Color.White)
                            }
                        }
                    }
                }

                HorizontalDivider(color = DesktopColors.Outline)

                when (sidePanelTab) {
                    "INSPECT" -> {
                        if (inspectedCard == null) {
                            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text("Click any card on the board or hand to inspect & act on it.", color = DesktopColors.Muted, fontSize = 12.sp)
                            }
                        } else {
                            val card = inspectedCard
                            val canControl = !isMultiplayer || card.controllerId == localPlayer.playerId
                            Column(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!card.imageUri.isNullOrBlank()) {
                                    AsyncImage(
                                        model = card.activeImageUri,
                                        contentDescription = card.name,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(260.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                }
                                Text(card.name, fontWeight = FontWeight.ExtraBold, color = Color.White, fontSize = 15.sp)
                                Text("${card.typeLine} • ${card.zone.name}", fontSize = 11.sp, color = DesktopColors.Cyan)
                                if (!card.oracleText.isNullOrBlank()) {
                                    Text(card.oracleText!!, fontSize = 11.sp, color = DesktopColors.Muted, maxLines = 6, overflow = TextOverflow.Ellipsis)
                                }

                                if (canControl) {
                                    HorizontalDivider(color = DesktopColors.Outline)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (card.zone == GameZone.BATTLEFIELD) {
                                            Button(onClick = { controller.dispatchAction(GameAction.TapCard(card.instanceId, !card.isTapped)) }) {
                                                Text(if (card.isTapped) "Untap" else "Tap")
                                            }
                                            OutlinedButton(onClick = { controller.dispatchAction(GameAction.ModifyCounter(card.instanceId, "+1/+1", 1)) }) {
                                                Text("+1/+1")
                                            }
                                            OutlinedButton(onClick = { controller.dispatchAction(GameAction.ModifyCounter(card.instanceId, "+1/+1", -1)) }) {
                                                Text("-1/-1")
                                            }
                                        } else {
                                            Button(onClick = { controller.dispatchAction(GameAction.MoveCard(card.instanceId, GameZone.BATTLEFIELD)) }) {
                                                Text("Play to Board")
                                            }
                                        }
                                        if (card.zone != GameZone.GRAVEYARD) {
                                            OutlinedButton(onClick = { controller.dispatchAction(GameAction.MoveCard(card.instanceId, GameZone.GRAVEYARD)) }) {
                                                Text("Graveyard")
                                            }
                                        }
                                        if (card.zone != GameZone.EXILE) {
                                            OutlinedButton(onClick = { controller.dispatchAction(GameAction.MoveCard(card.instanceId, GameZone.EXILE)) }) {
                                                Text("Exile")
                                            }
                                        }
                                        if (card.zone != GameZone.HAND) {
                                            OutlinedButton(onClick = { controller.dispatchAction(GameAction.MoveCard(card.instanceId, GameZone.HAND)) }) {
                                                Text("To Hand")
                                            }
                                        }
                                        if (card.zone != GameZone.LIBRARY) {
                                            OutlinedButton(onClick = { controller.dispatchAction(GameAction.MoveCard(card.instanceId, GameZone.LIBRARY)) }) {
                                                Text("Top of Lib")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    "CHAT" -> {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            QUICK_CHAT_MESSAGES.forEach { preset ->
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = DesktopColors.SurfaceHigh,
                                    border = BorderStroke(1.dp, DesktopColors.Gold.copy(alpha = 0.5f)),
                                    modifier = Modifier.clickable { controller.sendChatMessage(preset) }
                                ) {
                                    Text(preset, fontSize = 10.sp, color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                }
                            }
                        }
                        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            items(chatMessages, key = { it.id }) { msg ->
                                val ts = msg.matchElapsedSeconds?.let { "[${formatMatchTimer(it)}]" } ?: "[Lobby]"
                                Text(
                                    text = "$ts ${msg.senderName}: ${msg.text}",
                                    fontSize = 11.5.sp,
                                    color = if (msg.isSystemEvent) DesktopColors.Gold else Color.White
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = chatDraft,
                                onValueChange = { chatDraft = it.take(180) },
                                placeholder = { Text("Message...", fontSize = 12.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    controller.sendChatMessage(chatDraft)
                                    chatDraft = ""
                                },
                                enabled = chatDraft.isNotBlank()
                            ) { Text("Send") }
                        }
                    }

                    "LOG" -> {
                        val reversedLog = remember(state.actionLog) { state.actionLog.asReversed() }
                        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(reversedLog, key = { it.id }) { entry ->
                                val privateBadge = if (entry.hasPrivateDetailsFor(localPlayer.playerId)) " [Only You]" else ""
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = DesktopColors.SurfaceHigh,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text(
                                            text = "[${formatMatchTimer(entry.matchElapsedSeconds)}] T${entry.turnNumber} • ${entry.actorName}$privateBadge",
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = if (privateBadge.isNotEmpty()) DesktopColors.Emerald else DesktopColors.Gold
                                        )
                                        Text(
                                            text = entry.visibleMessageFor(localPlayer.playerId),
                                            fontSize = 11.5.sp,
                                            color = Color.White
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
private fun DesktopCardTile(
    card: CardInstance,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val borderColor = when {
        isSelected -> DesktopColors.Cyan
        card.isCommander -> DesktopColors.Gold
        else -> DesktopColors.Outline
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = DesktopColors.SurfaceContainer,
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxHeight()
            .aspectRatio(0.72f)
            .graphicsLayer { rotationZ = if (card.isTapped) 14f else 0f }
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (!card.imageUri.isNullOrBlank()) {
                AsyncImage(
                    model = card.activeImageUri,
                    contentDescription = card.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().padding(6.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(card.name, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(card.typeLine, fontSize = 8.5.sp, color = DesktopColors.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }

            // Counter badge
            val plusCounters = card.counters["+1/+1"] ?: 0
            if (plusCounters != 0) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = DesktopColors.Gold,
                    modifier = Modifier.align(Alignment.TopEnd).padding(3.dp)
                ) {
                    Text(
                        text = if (plusCounters > 0) "+$plusCounters/+$plusCounters" else "$plusCounters/$plusCounters",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.Black,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }

            // Bottom name strip
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.68f))
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Text(
                    text = card.name,
                    fontSize = 9.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
