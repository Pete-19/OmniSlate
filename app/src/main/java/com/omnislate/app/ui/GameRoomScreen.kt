package com.omnislate.app.ui

import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.omnislate.app.data.network.MultiplayerRole
import com.omnislate.app.data.network.PeerSeatStatus
import com.omnislate.app.data.network.RoomPhase
import com.omnislate.app.data.network.RoomSeatInfo
import com.omnislate.app.data.network.StartingPlayerRule
import com.omnislate.app.data.persistence.SavedDeck
import com.omnislate.app.domain.deck.DeckZone
import com.omnislate.app.ui.home.ChangeDeckCoverCardDialog
import com.omnislate.app.ui.home.CommanderPickerDialog
import com.omnislate.app.ui.home.RenameSavedDeckDialog
import com.omnislate.app.ui.home.SavedDeckRow
import com.omnislate.app.ui.home.SavedDecksPopupModal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameRoomScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val session = viewModel.session
    val lobby = session.lobby
    val decks = viewModel.decks

    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    val role by session.multiplayerRole.collectAsStateWithLifecycle()
    val localSeatPlayerId by session.localSeatPlayerId.collectAsStateWithLifecycle()
    val localFriendCode by session.localFriendCode.collectAsStateWithLifecycle()
    val savedFriends by session.friends.savedFriends.collectAsStateWithLifecycle()
    val onlineFriends by session.onlineFriends.collectAsStateWithLifecycle()
    val hostSeats by session.hostSeats.collectAsStateWithLifecycle()
    val guestStatus by session.guestStatus.collectAsStateWithLifecycle()
    val transportLabel by session.multiplayerTransportLabel.collectAsStateWithLifecycle()
    val incomingInvite by session.incomingInvite.collectAsStateWithLifecycle()

    val isResumingMatch by lobby.isResumingMultiplayerMatch.collectAsStateWithLifecycle()
    val activeMatchState by session.board.activeMatchState.collectAsStateWithLifecycle()
    val roomState by lobby.lobbyRoomState.collectAsStateWithLifecycle()
    val isLocalGuestReady by lobby.isLocalGuestReady.collectAsStateWithLifecycle()
    val sessionSideboardEntries by decks.sessionSideboardEntries.collectAsStateWithLifecycle()
    val hasSessionSideboardSwaps by decks.hasSessionSideboardSwaps.collectAsStateWithLifecycle()

    val deckNameInput by decks.deckNameInput.collectAsStateWithLifecycle()
    val deckParseResult by decks.deckParseResult.collectAsStateWithLifecycle()
    val selectedCommanderName by decks.selectedCommanderName.collectAsStateWithLifecycle()
    val savedDecks by decks.savedDecks.collectAsStateWithLifecycle()

    var showSavedDecksPopup by remember { mutableStateOf(false) }
    var showCommanderPickerDialog by remember { mutableStateOf(false) }
    var showSideboardModal by remember { mutableStateOf(false) }
    var showInviteFriendsDialog by remember { mutableStateOf(false) }
    var inspectedRoomSeat by remember { mutableStateOf<RoomSeatInfo?>(null) }
    var seatPendingKick by remember { mutableStateOf<RoomSeatInfo?>(null) }
    var showForceLaunchConfirm by remember { mutableStateOf(false) }
    var showResumeWarningConfirm by remember { mutableStateOf(false) }
    var showLeaveRoomConfirm by remember { mutableStateOf(false) }
    var deckPendingDeletion by remember { mutableStateOf<SavedDeck?>(null) }
    var deckPendingRename by remember { mutableStateOf<SavedDeck?>(null) }
    var deckPendingCoverChange by remember { mutableStateOf<SavedDeck?>(null) }
    var showEditLeavesRoomWarning by remember { mutableStateOf(false) }
    var deckPendingEditInBuilder by remember { mutableStateOf<SavedDeck?>(null) }

    val onlineFriendCount = remember(savedFriends, onlineFriends) {
        savedFriends.count { onlineFriends[it.friendCode.uppercase()]?.isOnline == true }
    }

    val deckFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val fileName = runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0 && cursor.moveToFirst()) cursor.getString(nameIdx) else null
                }
            }.getOrNull()
            viewModel.imports.importDeckFromUri(uri, fallbackFileName = fileName)
        }
    }

    BackHandler {
        showLeaveRoomConfirm = true
    }

    val activeRoom = roomState
    val isLiveMatchInRoom = activeRoom?.phase == RoomPhase.IN_MATCH &&
        activeMatchState?.isMultiplayerMatch == true
    val effectiveIsResuming = !isLiveMatchInRoom &&
        (isResumingMatch || !activeRoom?.resumedMatchId.isNullOrBlank())
    val isLockedMatchSeats = isLiveMatchInRoom || effectiveIsResuming
    val resumedMatchLabelId = activeMatchState?.matchId ?: activeRoom?.resumedMatchId.orEmpty()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = ArenaIcons.Bolt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = when {
                                    isLiveMatchInRoom -> "Active Match #$resumedMatchLabelId"
                                    effectiveIsResuming -> "Resume Room #$resumedMatchLabelId"
                                    activeRoom?.phase == RoomPhase.POST_MATCH -> "Post-Match Room"
                                    else -> "Game Room"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (role == MultiplayerRole.GUEST) {
                                    "Client • $transportLabel"
                                } else {
                                    "Host • $transportLabel"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    Row(
                        modifier = Modifier.padding(end = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (role != MultiplayerRole.GUEST) {
                            FilledTonalButton(
                                onClick = {
                                    session.friends.refreshFriendsOnlineStatus()
                                    showInviteFriendsDialog = true
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Icon(
                                    imageVector = ArenaIcons.People,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (onlineFriendCount > 0) "Invite ($onlineFriendCount)" else "Invite Friends",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { showLeaveRoomConfirm = true },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text(
                                text = "Leave",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScrollWithIndicator(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val currentInvite = incomingInvite
            if (currentInvite != null) {
                IncomingInviteBanner(
                    invite = currentInvite,
                    onAccept = { session.acceptIncomingInvite(currentInvite) },
                    onDismiss = session::dismissIncomingInvite
                )
            }

            // 1. Post-Match Banner & Series Scoreboard
            if (activeRoom != null && (activeRoom.phase == RoomPhase.POST_MATCH || activeRoom.gamesPlayed > 0)) {
                PostMatchScoreboardBanner(roomState = activeRoom)
            }

            // 1b. Resume Match Handshake Status Banner
            if (effectiveIsResuming && activeRoom != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (!activeRoom.resumeWarningMessage.isNullOrBlank()) {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                    } else {
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (!activeRoom.resumeWarningMessage.isNullOrBlank()) {
                            MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Resuming Saved Match #$resumedMatchLabelId • Turn ${activeRoom.resumedTurnNumber.coerceAtLeast(1)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (role == MultiplayerRole.GUEST) {
                                "Your saved seat, hand, and turn order are restored automatically."
                            } else {
                                "Friends just tap Resume Match on their phone to join automatically — seats, hands, and turn order are preserved."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!activeRoom.resumeWarningMessage.isNullOrBlank()) {
                            Text(
                                text = "⚠️ ${activeRoom.resumeWarningMessage}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // 2. Room Match Rules Card (Starting Life, Who Goes First, Hand Size, Open Decklists, Undo Rules)
            if (!isLockedMatchSeats && activeRoom != null) {
                RoomRulesConfigCard(
                    roomState = activeRoom,
                    isHost = role != MultiplayerRole.GUEST,
                    onSelectStartingLife = lobby::updateRoomStartingLife,
                    onSelectStartingHandSize = lobby::updateRoomStartingHandSize,
                    onSelectStartingPlayer = lobby::updateRoomStartingPlayer,
                    onToggleOpenDecklists = lobby::toggleRoomOpenDecklists,
                    onToggleAllowUndo = lobby::toggleRoomAllowUndo,
                    onToggleAllowUndoDuringOtherTurns = lobby::toggleRoomAllowUndoDuringOtherTurns,
                    onRollHighDie = lobby::rollHighDieInRoom
                )
            }

            // 3. Room Seats, Public Deck Profiles & Ready / Launch Controls
            ArenaSectionCard(
                accentColor = MaterialTheme.colorScheme.primary
            ) {
                val connectedCount = hostSeats.count { it.status == PeerSeatStatus.CONNECTED }
                val totalSeatsCount = activeRoom?.seats?.size ?: (1 + hostSeats.size)

                ArenaSectionHeader(
                    title = "Players in Room ($totalSeatsCount/4)",
                    subtitle = when {
                        isLiveMatchInRoom -> {
                            val turnNum = activeMatchState?.turnNumber ?: activeRoom?.resumedTurnNumber ?: 1
                            "Match #$resumedMatchLabelId in progress • Turn $turnNum • Rejoin board anytime"
                        }
                        role == MultiplayerRole.GUEST && effectiveIsResuming -> {
                            val localSeatName = activeRoom?.seats
                                ?.firstOrNull { it.seatPlayerId == localSeatPlayerId }?.displayName
                            if (guestStatus == PeerSeatStatus.CONNECTED) {
                                "Verified${localSeatName?.let { " as $it" }.orEmpty()} • Waiting for Host to resume match"
                            } else {
                                "Connecting to Resume Host (${guestStatus.label})..."
                            }
                        }
                        role == MultiplayerRole.GUEST -> {
                            if (guestStatus == PeerSeatStatus.CONNECTED) {
                                "Connected to Host • Load your deck below & Ready Up"
                            } else {
                                "Connecting to Host (${guestStatus.label})..."
                            }
                        }
                        effectiveIsResuming -> {
                            "${1 + connectedCount}/$totalSeatsCount pod players connected • Clockwise turn order locked"
                        }
                        else -> {
                            "${1 + connectedCount}/4 connected • Up to 4 players (1v1, 3P, or 4P pod)"
                        }
                    },
                    icon = ArenaIcons.People,
                    accentColor = MaterialTheme.colorScheme.primary,
                    trailing = if (role != MultiplayerRole.GUEST) {
                        {
                            FilledTonalButton(
                                onClick = {
                                    session.friends.refreshFriendsOnlineStatus()
                                    showInviteFriendsDialog = true
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Icon(
                                    imageVector = ArenaIcons.Plus,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Invite Friends", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    } else {
                        null
                    }
                )

                if (role != MultiplayerRole.GUEST && !isLockedMatchSeats) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (hostSeats.size < 3) {
                            OutlinedButton(
                                onClick = lobby::addRoomGuestSeat,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text("+ Add Open Seat (${totalSeatsCount}/4)", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (hostSeats.size >= 2) {
                            OutlinedButton(
                                onClick = lobby::shuffleRoomSeatOrder,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text("Shuffle Turn Order", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                if (role == MultiplayerRole.GUEST && guestStatus != PeerSeatStatus.CONNECTED) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                    )
                }

                if (activeRoom != null && activeRoom.seats.isNotEmpty()) {
                    val guestSeatsOnly = activeRoom.seats.filter { !it.isHost }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        activeRoom.seats.forEachIndexed { idx, seat ->
                            val isDesignatedFirst = when (activeRoom.startingPlayerRule) {
                                StartingPlayerRule.HOST -> seat.isHost
                                StartingPlayerRule.SEAT -> activeRoom.designatedFirstPlayerId == seat.seatPlayerId
                                StartingPlayerRule.LAST_LOSER -> activeRoom.lastLoserSeatId == seat.seatPlayerId
                                StartingPlayerRule.RANDOM -> false
                            }
                            val guestIdx = guestSeatsOnly.indexOfFirst { it.seatPlayerId == seat.seatPlayerId }
                            RoomSeatCard(
                                seat = seat,
                                seatOrderNumber = idx + 1,
                                isLocalSeat = seat.seatPlayerId == localSeatPlayerId,
                                isDesignatedFirst = isDesignatedFirst,
                                isResumingMatch = isLockedMatchSeats,
                                canManageSeat = role != MultiplayerRole.GUEST && !isLockedMatchSeats,
                                canReinviteSeat = role != MultiplayerRole.GUEST && isLockedMatchSeats,
                                canMoveUp = guestIdx > 0,
                                canMoveDown = guestIdx >= 0 && guestIdx < guestSeatsOnly.lastIndex,
                                onMoveUp = { lobby.moveRoomSeatOrder(seat.seatPlayerId, -1) },
                                onMoveDown = { lobby.moveRoomSeatOrder(seat.seatPlayerId, 1) },
                                onRemoveOrKick = { seatPendingKick = seat },
                                onReinviteSeat = { session.reinviteResumedMatchSeat(seat.seatPlayerId) },
                                onInspectDeck = { inspectedRoomSeat = it }
                            )
                        }
                    }
                }

                if (isLiveMatchInRoom) {
                    Button(
                        onClick = session::returnToActiveMultiplayerMatch,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Play,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Return to Live Match #$resumedMatchLabelId",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                } else if (role == MultiplayerRole.GUEST) {
                    if (effectiveIsResuming) {
                        val hostName = activeRoom?.seats?.firstOrNull { it.isHost }?.displayName ?: "Host"
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (guestStatus == PeerSeatStatus.CONNECTED) {
                                            "✓ Ready to Resume"
                                        } else {
                                            "Connecting to $hostName..."
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                    Text(
                                        text = "Waiting for $hostName to launch Match #$resumedMatchLabelId onto the tabletop.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (activeMatchState != null && activeRoom?.phase == RoomPhase.IN_MATCH) {
                                    FilledTonalButton(
                                        onClick = { session.navigateTo(AppDestination.TABLETOP) },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Board", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    } else {
                        val parseResult = deckParseResult
                        val hasLocalDeck = ((parseResult?.totalResolvedCount ?: 0) +
                            (parseResult?.unrecognizedCards?.sumOf { it.quantity } ?: 0)) > 0

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = lobby::toggleLocalGuestReady,
                                enabled = hasLocalDeck && guestStatus == PeerSeatStatus.CONNECTED,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isLocalGuestReady) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (isLocalGuestReady) ArenaIcons.Check else ArenaIcons.Play,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isLocalGuestReady) "✓ Ready! (Tap to Unready)" else "Ready Up for Match",
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1
                                )
                            }

                            if (activeMatchState != null && activeRoom?.phase == RoomPhase.IN_MATCH) {
                                FilledTonalButton(
                                    onClick = { session.navigateTo(AppDestination.TABLETOP) },
                                    modifier = Modifier.height(48.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text("Board", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        if (!hasLocalDeck) {
                            Text(
                                text = "Select or import a deck below to enable Ready Up.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                } else {
                    val connectedGuestSeats = activeRoom?.seats?.filter { !it.isHost && it.isConnected }.orEmpty()
                    val allConnectedGuestsReady = connectedGuestSeats.isNotEmpty() &&
                        connectedGuestSeats.all { it.isReady && (effectiveIsResuming || it.deckSummary != null) }
                    val hasResumeWarning = effectiveIsResuming && !activeRoom?.resumeWarningMessage.isNullOrBlank()
                    val canLaunch = effectiveIsResuming || connectedCount > 0

                    Button(
                        onClick = {
                            if (hasResumeWarning) {
                                showResumeWarningConfirm = true
                            } else if (!effectiveIsResuming && !allConnectedGuestsReady && connectedGuestSeats.isNotEmpty()) {
                                showForceLaunchConfirm = true
                            } else {
                                session.launchHostMultiplayerMatch()
                            }
                        },
                        enabled = canLaunch,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Play,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                effectiveIsResuming && connectedCount == 0 ->
                                    "Waiting for Pod to Reconnect (or Tap to Open Board)"
                                effectiveIsResuming ->
                                    "Resume Saved Match ($connectedCount/${hostSeats.size} Connected)"
                                allConnectedGuestsReady -> "Launch Match (All Ready ✓)"
                                connectedCount > 0 -> "Launch Match (${connectedGuestSeats.count { it.isReady }}/$connectedCount Ready)"
                                else -> "Waiting for Friend to Connect..."
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    if (!canLaunch) {
                        OutlinedButton(
                            onClick = {
                                session.friends.refreshFriendsOnlineStatus()
                                showInviteFriendsDialog = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = ArenaIcons.People,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (onlineFriendCount > 0) {
                                    "Invite Friends to Room ($onlineFriendCount Online)"
                                } else {
                                    "Invite Friends to Room"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 4. Your Room Loadout (Deck Loading, Commander & Sideboard live inside the Room!)
            if (!isLockedMatchSeats) {
                val parseResult = deckParseResult
                val totalCards = (parseResult?.totalResolvedCount ?: 0) +
                    (parseResult?.unrecognizedCards?.sumOf { it.quantity } ?: 0)
                val equippedSavedDeck = remember(savedDecks, deckNameInput) {
                    savedDecks.firstOrNull { deckNameInput.equals(it.name, ignoreCase = true) }
                }

                ArenaSectionCard {
                    ArenaSectionHeader(
                        title = "Your Deck Loadout",
                        subtitle = if (totalCards > 0) {
                            "${deckNameInput.ifBlank { "Loaded Deck" }} ($totalCards cards)" +
                                (if (hasSessionSideboardSwaps) " • Sideboarded ✓" else "") +
                                " • Cmdr: ${selectedCommanderName ?: "None"}"
                        } else {
                            "Load or import your deck for this match"
                        },
                        icon = ArenaIcons.Cards,
                        accentColor = MaterialTheme.colorScheme.primary,
                        trailing = {
                            if (savedDecks.isNotEmpty()) {
                                Button(
                                    onClick = { showSavedDecksPopup = true },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Icon(
                                        imageVector = ArenaIcons.Folder,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Select Deck (${savedDecks.size})", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    )

                    if (equippedSavedDeck != null) {
                        SavedDeckRow(
                            deck = equippedSavedDeck,
                            isActivePlayerDeck = true,
                            isSelectedAsOpponent = false,
                            showOpponentToggle = false,
                            onLoadForPlayer = {},
                            onEditDeck = {
                                deckPendingEditInBuilder = equippedSavedDeck
                                showEditLeavesRoomWarning = true
                            },
                            onRename = { deckPendingRename = equippedSavedDeck },
                            onChangeCoverCard = { deckPendingCoverChange = equippedSavedDeck },
                            onDelete = { deckPendingDeletion = equippedSavedDeck }
                        )
                    } else if (totalCards > 0) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = deckNameInput.ifBlank { "Loaded Deck" },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        ArenaStatusPill(
                                            text = "Equipped (You)",
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        text = "$totalCards cards • Cmdr: ${selectedCommanderName ?: "None"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        deckPendingEditInBuilder = null
                                        showEditLeavesRoomWarning = true
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Icon(
                                        imageVector = ArenaIcons.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Edit", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }

                    if (totalCards > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { showCommanderPickerDialog = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = ArenaIcons.Crown,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Commander", maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = { showSideboardModal = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = ArenaIcons.Layers,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                val sbQty = sessionSideboardEntries
                                    .filter { it.zone == DeckZone.SIDEBOARD }
                                    .sumOf { it.quantity }
                                Text(
                                    text = if (sbQty > 0) "Sideboard ($sbQty)" else "Sideboard",
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (savedDecks.size > 1 || (savedDecks.isNotEmpty() && equippedSavedDeck == null)) {
                            OutlinedButton(
                                onClick = { showSavedDecksPopup = true },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1.1f)
                            ) {
                                Icon(
                                    imageVector = ArenaIcons.Cards,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Change Deck", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        OutlinedButton(
                            onClick = { deckFileLauncher.launch(arrayOf("*/*")) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Folder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Load File", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                val clip = clipboardManager.getText()?.text
                                if (!clip.isNullOrBlank()) {
                                    viewModel.imports.importDeckFromClipboardText(clip)
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Clipboard,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Paste List", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            // 5. Room Roll-Off & Quick Status / Chat Card
            if (activeRoom != null) {
                RoomRollAndChatCard(
                    chatLog = activeRoom.chatLog,
                    onSendChat = lobby::sendRoomChatMessage,
                    onRollHighDie = lobby::rollHighDieInRoom
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }

    if (showSavedDecksPopup) {
        SavedDecksPopupModal(
            savedDecks = savedDecks,
            activeDeckName = deckNameInput,
            showOpponentControls = false,
            onLoadForPlayer = { saved ->
                decks.loadSavedDeck(saved)
                showSavedDecksPopup = false
            },
            onEditDeck = { saved ->
                deckPendingEditInBuilder = saved
                showEditLeavesRoomWarning = true
            },
            onRenameDeck = { saved -> deckPendingRename = saved },
            onChangeCoverCard = { saved -> deckPendingCoverChange = saved },
            onDeleteDeck = { saved -> deckPendingDeletion = saved },
            onDismiss = { showSavedDecksPopup = false }
        )
    }

    if (showEditLeavesRoomWarning) {
        val targetDeck = deckPendingEditInBuilder
        AlertDialog(
            onDismissRequest = {
                showEditLeavesRoomWarning = false
                deckPendingEditInBuilder = null
            },
            title = {
                Text(
                    text = if (targetDeck != null) {
                        "Leave Game Room to Edit \"${targetDeck.name}\"?"
                    } else {
                        "Leave Game Room to Open Deck Builder?"
                    },
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (role == MultiplayerRole.GUEST) {
                        "Opening the Deck Builder will leave this Game Room and disconnect you from the Host.\n\nTip: You can still swap cards using In-Room Sideboarding or change your Commander without leaving the room."
                    } else {
                        "Opening the Deck Builder will close this Game Room and disconnect any players in the room.\n\nTip: You can still swap cards using In-Room Sideboarding or change your Commander without leaving the room."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val deckToEdit = deckPendingEditInBuilder
                        showEditLeavesRoomWarning = false
                        deckPendingEditInBuilder = null
                        showSavedDecksPopup = false
                        if (deckToEdit != null) {
                            session.openDeckBuilderWithSavedDeck(deckToEdit)
                        } else {
                            session.openDeckBuilderWithActiveDeck()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Leave Room & Edit", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showEditLeavesRoomWarning = false
                        deckPendingEditInBuilder = null
                    }
                ) {
                    Text("Stay in Room")
                }
            }
        )
    }

    val currentParsedForCmd = deckParseResult
    if (currentParsedForCmd != null && showCommanderPickerDialog) {
        CommanderPickerDialog(
            parseResult = currentParsedForCmd,
            selectedCommanderName = selectedCommanderName,
            onSelectCommander = { chosen ->
                decks.selectCommanderName(chosen)
                showCommanderPickerDialog = false
            },
            onDismiss = { showCommanderPickerDialog = false }
        )
    }

    if (showSideboardModal) {
        SideboardSwapModal(
            deckName = deckNameInput.ifBlank { "Loaded Deck" },
            entries = sessionSideboardEntries,
            hasSwaps = hasSessionSideboardSwaps,
            onSwapCard = decks::swapSessionSideboardCard,
            onResetSwaps = decks::resetSessionSideboardSwaps,
            onDismiss = { showSideboardModal = false }
        )
    }

    if (showInviteFriendsDialog) {
        RoomInviteFriendsDialog(
            localFriendCode = localFriendCode,
            savedFriends = savedFriends,
            onlineFriends = onlineFriends,
            hostSeats = hostSeats,
            onScanFriends = session.friends::refreshFriendsOnlineStatus,
            onAddFriendByCode = session.friends::addFriendByCode,
            onConfirmFriendRequest = session.friends::confirmFriendRequest,
            onDenyOrCancelFriendRequest = session.friends::denyOrCancelFriendRequest,
            onInviteAndConnectFriend = { friend ->
                session.inviteAndConnectFriend(friend)
            },
            onRemoveFriend = session.friends::removeSavedFriend,
            onCopyCode = { code -> clipboardManager.setText(AnnotatedString(code)) },
            onDismiss = { showInviteFriendsDialog = false }
        )
    }

    inspectedRoomSeat?.let { targetSeat ->
        val canViewFull = (roomState?.openDecklists == true) ||
            (targetSeat.seatPlayerId == localSeatPlayerId)
        DeckProfileDialog(
            seat = targetSeat,
            canViewFullCardList = canViewFull,
            onDismiss = { inspectedRoomSeat = null }
        )
    }

    val pendingKickSeat = seatPendingKick
    if (pendingKickSeat != null) {
        AlertDialog(
            onDismissRequest = { seatPendingKick = null },
            title = {
                Text(
                    text = "Remove \"${pendingKickSeat.displayName}\" from Room?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "This will disconnect ${pendingKickSeat.displayName} from the current Game Room.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        lobby.removeOrKickRoomGuestSeat(pendingKickSeat.seatPlayerId)
                        seatPendingKick = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Remove Player", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { seatPendingKick = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showForceLaunchConfirm) {
        AlertDialog(
            onDismissRequest = { showForceLaunchConfirm = false },
            title = { Text("Not All Players Ready", fontWeight = FontWeight.Bold) },
            text = {
                Text("One or more connected guests are still selecting a deck or haven't tapped Ready. Launch the match anyway?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showForceLaunchConfirm = false
                        session.launchHostMultiplayerMatch()
                    }
                ) {
                    Text("Launch Anyway", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showForceLaunchConfirm = false }) {
                    Text("Wait")
                }
            }
        )
    }

    if (showResumeWarningConfirm) {
        AlertDialog(
            onDismissRequest = { showResumeWarningConfirm = false },
            title = { Text("Resume Save Mismatch Detected", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    activeRoom?.resumeWarningMessage
                        ?: "A connected player reported a different or newer save copy. Resuming now will sync everyone to the Host's saved board state."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResumeWarningConfirm = false
                        session.launchHostMultiplayerMatch()
                    }
                ) {
                    Text("Resume With Host's Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResumeWarningConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showLeaveRoomConfirm) {
        AlertDialog(
            onDismissRequest = { showLeaveRoomConfirm = false },
            title = {
                Text(
                    text = if (isLiveMatchInRoom) "Leave Live Match Room?" else "Leave Game Room?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = when {
                        isLiveMatchInRoom && role == MultiplayerRole.GUEST ->
                            "Disconnect from Match #$resumedMatchLabelId and return to the Multiplayer Lobby? Your match is saved and you can reconnect anytime."
                        isLiveMatchInRoom ->
                            "Close this live match session and return to the Multiplayer Lobby? Match #$resumedMatchLabelId is auto-saved on everyone's device and can be resumed anytime from Saved Matches."
                        else ->
                            "Disconnect from the current Game Room and return to the Multiplayer Lobby?"
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLeaveRoomConfirm = false
                        session.leaveGameRoomToLobby()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Leave Room", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveRoomConfirm = false }) {
                    Text("Stay")
                }
            }
        )
    }

    val pendingRenameDeck = deckPendingRename
    if (pendingRenameDeck != null) {
        RenameSavedDeckDialog(
            deck = pendingRenameDeck,
            existingDeckNames = savedDecks
                .filter { it.deckId != pendingRenameDeck.deckId }
                .map { it.name },
            onConfirmRename = { newName ->
                decks.renameSavedDeck(pendingRenameDeck.deckId, newName)
                deckPendingRename = null
            },
            onDismiss = { deckPendingRename = null }
        )
    }

    val pendingCoverDeck = deckPendingCoverChange
    if (pendingCoverDeck != null) {
        ChangeDeckCoverCardDialog(
            deck = pendingCoverDeck,
            onLoadDeckCards = decks::loadCoverCardOptionsForDeck,
            onSearchDbCards = decks::searchCoverCardOptionsInDb,
            onSelectCoverCard = { cardName, imageUri ->
                decks.updateSavedDeckCoverCard(pendingCoverDeck.deckId, cardName, imageUri)
                deckPendingCoverChange = null
            },
            onDismiss = { deckPendingCoverChange = null }
        )
    }

    val pendingDeleteDeck = deckPendingDeletion
    if (pendingDeleteDeck != null) {
        AlertDialog(
            onDismissRequest = { deckPendingDeletion = null },
            title = {
                Text(
                    text = "Delete \"${pendingDeleteDeck.name}\"?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to permanently delete this saved deck (${pendingDeleteDeck.cardCount} cards • ${pendingDeleteDeck.formatLabel})?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        decks.deleteSavedDeck(pendingDeleteDeck.deckId)
                        deckPendingDeletion = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Icon(
                        imageVector = ArenaIcons.Trash,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Delete Deck", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deckPendingDeletion = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
