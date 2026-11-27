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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.phaseshift.app.data.persistence.FriendRelationStatus
import com.phaseshift.app.game.model.formatMatchTimer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DesktopPlayScreen(controller: DesktopController) {
    val savedDecks by controller.savedDecks.collectAsState()
    val activeDeckId by controller.activeDeckId.collectAsState()
    val savedMatches by controller.savedMatches.collectAsState()
    val activeMatch by controller.activeMatch.collectAsState()
    val isBusy by controller.isBusy.collectAsState()

    var startingLife by remember { mutableIntStateOf(40) }
    var playerCount by remember { mutableIntStateOf(2) }

    val selectedDeck = savedDecks.firstOrNull { it.deckId == activeDeckId } ?: savedDecks.firstOrNull()

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Left: Solo Goldfish Launcher
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = DesktopColors.Surface,
            border = BorderStroke(1.dp, DesktopColors.Outline),
            modifier = Modifier
                .weight(0.52f)
                .fillMaxHeight()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "PhaseShift Desktop — Play",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = DesktopColors.Gold
                )
                Text(
                    text = "Test decks solo or cross-play live against Android & Desktop friends over Wi-Fi Direct or Internet Relay.",
                    style = MaterialTheme.typography.bodySmall,
                    color = DesktopColors.Muted
                )

                HorizontalDivider(color = DesktopColors.Outline)

                // Active deck summary
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = DesktopColors.SurfaceHigh,
                    border = BorderStroke(1.dp, DesktopColors.Gold.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("ACTIVE DECK", fontSize = 10.sp, color = DesktopColors.Gold, fontWeight = FontWeight.Bold)
                            Text(
                                text = selectedDeck?.name ?: "No Deck Selected",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "${selectedDeck?.formatLabel ?: ""} • ${selectedDeck?.cardCount ?: 0} cards" +
                                    (selectedDeck?.commanderName?.let { " • Cmdr: $it" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = DesktopColors.Muted
                            )
                        }
                        OutlinedButton(onClick = { controller.selectTab(DesktopScreenTab.DECKS) }) {
                            Text("Change Deck")
                        }
                    }
                }

                // Starting life & pod size
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Starting Life", style = MaterialTheme.typography.labelMedium, color = DesktopColors.Muted)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(20, 25, 40).forEach { life ->
                                val selected = startingLife == life
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) DesktopColors.Gold.copy(alpha = 0.22f) else DesktopColors.SurfaceHigh,
                                    border = BorderStroke(1.dp, if (selected) DesktopColors.Gold else DesktopColors.Outline),
                                    modifier = Modifier.clickable { startingLife = life }
                                ) {
                                    Text(
                                        text = "$life",
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) DesktopColors.Gold else Color.White,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Pod Size", style = MaterialTheme.typography.labelMedium, color = DesktopColors.Muted)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(2 to "1v1", 3 to "3P", 4 to "4P").forEach { (count, label) ->
                                val selected = playerCount == count
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) DesktopColors.Cyan.copy(alpha = 0.22f) else DesktopColors.SurfaceHigh,
                                    border = BorderStroke(1.dp, if (selected) DesktopColors.Cyan else DesktopColors.Outline),
                                    modifier = Modifier.clickable { playerCount = count }
                                ) {
                                    Text(
                                        text = label,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) DesktopColors.Cyan else Color.White,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { controller.startSoloMatch(startingLife = startingLife, playerCount = playerCount) },
                        enabled = !isBusy && selectedDeck != null,
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Resolving Scryfall Art...")
                        } else {
                            Text("Start Solo Tabletop", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    OutlinedButton(
                        onClick = { controller.openHostRoom() },
                        modifier = Modifier.height(46.dp)
                    ) {
                        Text("Host Cross-Play Room")
                    }
                }

                if (activeMatch != null) {
                    Button(
                        onClick = { controller.selectTab(DesktopScreenTab.TABLETOP) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DesktopColors.Cyan,
                            contentColor = Color(0xFF041420)
                        ),
                        modifier = Modifier.fillMaxWidth().height(42.dp)
                    ) {
                        Text(
                            text = "Return to Active Match (Turn ${activeMatch!!.turnNumber})",
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                HorizontalDivider(color = DesktopColors.Outline)
                Text(
                    text = "Desktop Shortcuts on Tabletop:  D = Draw  •  U = Untap All  •  Space = Next Phase  •  Ctrl+Z = Undo",
                    style = MaterialTheme.typography.labelSmall,
                    color = DesktopColors.Muted
                )
            }
        }

        // Right: Saved Matches
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = DesktopColors.Surface,
            border = BorderStroke(1.dp, DesktopColors.Outline),
            modifier = Modifier
                .weight(0.48f)
                .fillMaxHeight()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Saved Matches (${savedMatches.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
                Text(
                    text = "Stored in ${controller.dataDir.absolutePath}",
                    style = MaterialTheme.typography.labelSmall,
                    color = DesktopColors.Muted
                )
                HorizontalDivider(color = DesktopColors.Outline)

                if (savedMatches.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No saved matches yet.", color = DesktopColors.Muted)
                    }
                } else {
                    val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(savedMatches, key = { it.matchId }) { summary ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = DesktopColors.SurfaceHigh,
                                border = BorderStroke(1.dp, DesktopColors.Outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = summary.playerNames.joinToString(" vs. "),
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "Turn ${summary.turnNumber} • ${if (summary.isMultiplayerMatch) "Multiplayer" else "Solo"} • ${fmt.format(Date(summary.lastUpdatedTimestamp))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = DesktopColors.Muted
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Button(onClick = { controller.resumeSavedMatch(summary.matchId) }) {
                                            Text("Resume")
                                        }
                                        TextButton(onClick = { controller.deleteSavedMatch(summary.matchId) }) {
                                            Text("Delete", color = DesktopColors.Crimson)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopMultiplayerScreen(controller: DesktopController) {
    val profile by controller.profile.collectAsState()
    val friends by controller.savedFriends.collectAsState()
    val onlineFriends by controller.network.onlineFriends.collectAsState()
    val role by controller.network.role.collectAsState()
    val roomState by controller.lobbyRoomState.collectAsState()
    val transportLabel by controller.network.transportLabel.collectAsState()
    val isLocalGuestReady by controller.isLocalGuestReady.collectAsState()
    val isBusy by controller.isBusy.collectAsState()
    val clipboard = LocalClipboardManager.current

    var displayNameDraft by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var friendCodeInput by remember { mutableStateOf("") }
    var chatDraft by remember { mutableStateOf("") }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Left: Identity + Friends
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = DesktopColors.Surface,
            border = BorderStroke(1.dp, DesktopColors.Outline),
            modifier = Modifier
                .weight(0.45f)
                .fillMaxHeight()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Cross-Play Friends (Android & Desktop)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = DesktopColors.Cyan
                )

                // Your Friend Code & Name
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = DesktopColors.SurfaceHigh,
                    border = BorderStroke(1.dp, DesktopColors.Cyan.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("YOUR FRIEND CODE", fontSize = 10.sp, color = DesktopColors.Cyan, fontWeight = FontWeight.Bold)
                                Text(
                                    text = profile.friendCode.ifEmpty { "......" },
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { clipboard.setText(AnnotatedString(profile.friendCode)) }) {
                                    Text("Copy")
                                }
                                OutlinedButton(onClick = { controller.scanFriendsOnline() }) {
                                    Text("Scan LAN/Net")
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = displayNameDraft,
                                onValueChange = { displayNameDraft = it.take(28) },
                                label = { Text("Display Name") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { controller.updateDisplayName(displayNameDraft) },
                                enabled = displayNameDraft.isNotBlank() && displayNameDraft != profile.displayName
                            ) {
                                Text("Save")
                            }
                        }
                    }
                }

                // Add Friend
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = friendCodeInput,
                        onValueChange = { friendCodeInput = it.uppercase().take(8) },
                        label = { Text("Friend's 6-Char Code") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            controller.addFriendByCode(friendCodeInput)
                            friendCodeInput = ""
                        },
                        enabled = friendCodeInput.trim().length >= 4
                    ) {
                        Text("Add Friend")
                    }
                }

                HorizontalDivider(color = DesktopColors.Outline)

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (friends.isEmpty()) {
                        item {
                            Text(
                                text = "Add your Android phone's Friend Code above to connect over Wi-Fi Direct or Internet Relay.",
                                style = MaterialTheme.typography.bodySmall,
                                color = DesktopColors.Muted
                            )
                        }
                    }
                    items(friends, key = { it.friendCode }) { friend ->
                        val online = onlineFriends[friend.friendCode.uppercase()]
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = DesktopColors.SurfaceHigh,
                            border = BorderStroke(
                                1.dp,
                                if (online != null) DesktopColors.Emerald.copy(alpha = 0.6f) else DesktopColors.Outline
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${friend.displayName} (${friend.friendCode})",
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    val statusText = when (friend.status) {
                                        FriendRelationStatus.INCOMING_REQUEST -> "Incoming Request"
                                        FriendRelationStatus.SENT -> "Request Sent"
                                        FriendRelationStatus.CONFIRMED -> when {
                                            online?.isSameWifiLan == true -> "Online • Same Wi-Fi (Instant)"
                                            online != null -> "Online • Internet Relay"
                                            else -> "Confirmed Friend"
                                        }
                                    }
                                    Text(
                                        text = statusText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (online != null) DesktopColors.Emerald else DesktopColors.Muted
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    when (friend.status) {
                                        FriendRelationStatus.INCOMING_REQUEST -> {
                                            Button(onClick = { controller.confirmFriendRequest(friend.friendCode) }) {
                                                Text("Accept")
                                            }
                                        }
                                        FriendRelationStatus.CONFIRMED -> {
                                            Button(onClick = {
                                                controller.openHostRoom()
                                                controller.network.inviteFriendToHostRoom(friend.friendCode)
                                            }) {
                                                Text("Invite")
                                            }
                                        }
                                        FriendRelationStatus.SENT -> {
                                            OutlinedButton(onClick = { controller.addFriendByCode(friend.friendCode) }) {
                                                Text("Resend")
                                            }
                                        }
                                    }
                                    TextButton(onClick = { controller.removeOrDenyFriend(friend.friendCode) }) {
                                        Text("✕", color = DesktopColors.Crimson)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Right: Game Room Lobby
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = DesktopColors.Surface,
            border = BorderStroke(1.dp, DesktopColors.Outline),
            modifier = Modifier
                .weight(0.55f)
                .fillMaxHeight()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = when (role) {
                                DesktopRole.HOST -> "Game Room (Hosting)"
                                DesktopRole.GUEST -> "Game Room (Guest)"
                                DesktopRole.SOLO -> "Game Room"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = DesktopColors.Gold
                        )
                        Text(
                            text = "Transport: $transportLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = DesktopColors.Cyan
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (role == DesktopRole.SOLO) {
                            Button(onClick = { controller.openHostRoom() }) {
                                Text("Create Host Room")
                            }
                        } else {
                            if (role == DesktopRole.HOST) {
                                OutlinedButton(onClick = { controller.network.addGuestSeat() }) {
                                    Text("+ Seat")
                                }
                            }
                            OutlinedButton(onClick = {
                                controller.network.disconnectAndResetToSolo()
                            }) {
                                Text("Leave Room", color = DesktopColors.Crimson)
                            }
                        }
                    }
                }

                HorizontalDivider(color = DesktopColors.Outline)

                val currentRoom = roomState
                if (currentRoom == null) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Click \"Create Host Room\" or invite a friend on the left — or accept an incoming invite from Android.",
                            color = DesktopColors.Muted
                        )
                    }
                } else {
                    // Seats
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("SEATS (${currentRoom.seats.size}/4)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = DesktopColors.Muted)
                        currentRoom.seats.forEach { seat ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = DesktopColors.SurfaceHigh,
                                border = BorderStroke(
                                    1.dp,
                                    if (seat.isConnected) DesktopColors.Emerald.copy(alpha = 0.5f) else DesktopColors.Outline
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "${seat.displayName}${if (seat.isHost) " (Host)" else ""}",
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Text(
                                            text = seat.deckSummary?.let { "${it.deckName} (${it.totalMainAndCommander} cards)" }
                                                ?: "No deck synced yet",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = DesktopColors.Muted
                                        )
                                    }
                                    Text(
                                        text = when {
                                            !seat.isConnected -> "Waiting..."
                                            seat.isReady -> "READY ✓"
                                            else -> "Connected"
                                        },
                                        fontWeight = FontWeight.Bold,
                                        color = if (seat.isReady) DesktopColors.Emerald else DesktopColors.Gold
                                    )
                                }
                            }
                        }
                    }

                    // Host Match Rules (including Undo rules)
                    if (role == DesktopRole.HOST) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = DesktopColors.SurfaceHigh,
                            border = BorderStroke(1.dp, DesktopColors.Outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FlowRow(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Life: ", style = MaterialTheme.typography.labelSmall, color = DesktopColors.Muted)
                                    listOf(20, 40).forEach { life ->
                                        TextButton(onClick = { controller.updateRoomRules { it.copy(startingLife = life) } }) {
                                            Text(
                                                text = "$life",
                                                color = if (currentRoom.startingLife == life) DesktopColors.Gold else DesktopColors.Muted,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = currentRoom.allowUndo,
                                        onCheckedChange = { enabled ->
                                            controller.updateRoomRules { it.copy(allowUndo = enabled) }
                                        }
                                    )
                                    Text("Allow Undos", style = MaterialTheme.typography.labelMedium)
                                }
                                if (currentRoom.allowUndo) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = currentRoom.allowUndoDuringOtherTurns,
                                            onCheckedChange = { enabled ->
                                                controller.updateRoomRules { it.copy(allowUndoDuringOtherTurns = enabled) }
                                            }
                                        )
                                        Text("Undo on Any Turn", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }

                    // Room Chat
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = DesktopColors.Bg,
                        border = BorderStroke(1.dp, DesktopColors.Outline),
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize().padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(currentRoom.chatLog, key = { it.id }) { msg ->
                                val ts = msg.matchElapsedSeconds?.let { "[${formatMatchTimer(it)}] " }.orEmpty()
                                Text(
                                    text = "$ts${msg.senderName}: ${msg.text}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (msg.isSystemEvent) DesktopColors.Gold else Color.White
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = chatDraft,
                            onValueChange = { chatDraft = it.take(180) },
                            placeholder = { Text("Room chat...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                controller.sendChatMessage(chatDraft)
                                chatDraft = ""
                            },
                            enabled = chatDraft.isNotBlank()
                        ) {
                            Text("Send")
                        }
                    }

                    // Launch / Ready CTA
                    if (role == DesktopRole.HOST) {
                        val hasConnectedGuest = currentRoom.seats.any { !it.isHost && it.isConnected }
                        Button(
                            onClick = { controller.startHostMultiplayerMatch() },
                            enabled = !isBusy && hasConnectedGuest,
                            modifier = Modifier.fillMaxWidth().height(44.dp)
                        ) {
                            Text(
                                text = if (hasConnectedGuest) "Start Multiplayer Match" else "Waiting for at least 1 friend to connect...",
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    } else if (role == DesktopRole.GUEST) {
                        Button(
                            onClick = { controller.toggleGuestReady() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isLocalGuestReady) DesktopColors.Emerald else DesktopColors.Gold,
                                contentColor = Color(0xFF0A0D14)
                            ),
                            modifier = Modifier.fillMaxWidth().height(44.dp)
                        ) {
                            Text(
                                text = if (isLocalGuestReady) "Ready ✓ (Waiting for Host to Start)" else "Mark Ready",
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DesktopDecksScreen(controller: DesktopController) {
    val savedDecks by controller.savedDecks.collectAsState()
    val activeDeckId by controller.activeDeckId.collectAsState()

    var deckName by remember { mutableStateOf("") }
    var deckFormat by remember { mutableStateOf("Commander") }
    var deckRawText by remember { mutableStateOf("") }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Saved Decks List
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = DesktopColors.Surface,
            border = BorderStroke(1.dp, DesktopColors.Outline),
            modifier = Modifier
                .weight(0.44f)
                .fillMaxHeight()
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Saved Decks (${savedDecks.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = DesktopColors.Gold
                )
                HorizontalDivider(color = DesktopColors.Outline)
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                    items(savedDecks, key = { it.deckId }) { deck ->
                        val isActive = deck.deckId == activeDeckId
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isActive) DesktopColors.Gold.copy(alpha = 0.14f) else DesktopColors.SurfaceHigh,
                            border = BorderStroke(1.dp, if (isActive) DesktopColors.Gold else DesktopColors.Outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    controller.selectActiveDeck(deck.deckId)
                                    deckName = deck.name
                                    deckFormat = deck.formatLabel
                                    deckRawText = deck.rawContent
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = deck.name + if (isActive) " (Active)" else "",
                                        fontWeight = FontWeight.Bold,
                                        color = if (isActive) DesktopColors.Gold else Color.White
                                    )
                                    Text(
                                        text = "${deck.formatLabel} • ${deck.cardCount} cards",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = DesktopColors.Muted
                                    )
                                }
                                if (savedDecks.size > 1) {
                                    TextButton(onClick = { controller.deleteDeck(deck.deckId) }) {
                                        Text("Delete", color = DesktopColors.Crimson)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Import / Edit Deck
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = DesktopColors.Surface,
            border = BorderStroke(1.dp, DesktopColors.Outline),
            modifier = Modifier
                .weight(0.56f)
                .fillMaxHeight()
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Import / Save Deck (Plaintext, Moxfield, Archidekt, Cockatrice .cod)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = deckName,
                        onValueChange = { deckName = it },
                        label = { Text("Deck Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = deckFormat,
                        onValueChange = { deckFormat = it },
                        label = { Text("Format") },
                        singleLine = true,
                        modifier = Modifier.width(160.dp)
                    )
                }
                OutlinedTextField(
                    value = deckRawText,
                    onValueChange = { deckRawText = it },
                    label = { Text("Paste Decklist or Cockatrice XML") },
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { controller.saveDeck(deckName, deckRawText, deckFormat) },
                        enabled = deckRawText.isNotBlank()
                    ) {
                        Text("Save & Set Active", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(onClick = {
                        deckName = "New Deck"
                        deckRawText = ""
                    }) {
                        Text("Clear")
                    }
                }
            }
        }
    }
}
