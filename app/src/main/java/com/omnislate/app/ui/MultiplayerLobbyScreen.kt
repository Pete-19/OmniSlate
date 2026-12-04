package com.omnislate.app.ui

import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.omnislate.app.data.network.FriendOnlineStatus
import com.omnislate.app.data.network.MatchResumeCoordinator
import com.omnislate.app.data.network.MultiplayerRole
import com.omnislate.app.data.network.PeerSeatState
import com.omnislate.app.data.network.PeerSeatStatus
import com.omnislate.app.data.network.RoomPhase
import com.omnislate.app.data.network.RoomSeatInfo
import com.omnislate.app.data.network.StartingPlayerRule
import com.omnislate.app.data.persistence.FriendRelationStatus
import com.omnislate.app.data.persistence.MatchSummary
import com.omnislate.app.data.persistence.SavedDeck
import com.omnislate.app.data.persistence.SavedFriend
import com.omnislate.app.domain.deck.DeckZone
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiplayerLobbyScreen(
    viewModel: MainViewModel,
    bottomBar: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val clipboardManager = LocalClipboardManager.current

    val role by viewModel.multiplayerRole.collectAsStateWithLifecycle()
    val localFriendCode by viewModel.localFriendCode.collectAsStateWithLifecycle()
    val localPlayerName by viewModel.localPlayerDisplayName.collectAsStateWithLifecycle()
    val savedFriends by viewModel.savedFriends.collectAsStateWithLifecycle()
    val onlineFriends by viewModel.onlineFriends.collectAsStateWithLifecycle()
    val incomingInvite by viewModel.incomingInvite.collectAsStateWithLifecycle()
    val waitingToJoinResumedMatchId by viewModel.waitingToJoinResumedMatchId.collectAsStateWithLifecycle()
    val pendingSeatSelectionMatch by viewModel.pendingResumeSeatSelectionMatch.collectAsStateWithLifecycle()
    val savedMatches by viewModel.savedMatches.collectAsStateWithLifecycle()

    val isResumingMatch by viewModel.isResumingMultiplayerMatch.collectAsStateWithLifecycle()
    val activeMatchState by viewModel.activeMatchState.collectAsStateWithLifecycle()
    val lobbyRoomState by viewModel.lobbyRoomState.collectAsStateWithLifecycle()

    val hostSeats by viewModel.hostSeats.collectAsStateWithLifecycle()
    val guestStatus by viewModel.guestStatus.collectAsStateWithLifecycle()
    val transportLabel by viewModel.multiplayerTransportLabel.collectAsStateWithLifecycle()

    var newFriendCodeInput by remember { mutableStateOf("") }
    var copiedMyCode by remember { mutableStateOf(false) }
    var showAddFriendForm by remember { mutableStateOf(false) }
    var friendPendingRemoval by remember { mutableStateOf<SavedFriend?>(null) }
    var matchPendingDeletion by remember { mutableStateOf<MatchSummary?>(null) }

    val hasSavedCustomName = remember(localPlayerName) {
        val trimmed = localPlayerName.trim()
        trimmed.isNotEmpty() &&
            !trimmed.equals("Player", ignoreCase = true) &&
            !trimmed.equals("Player 1", ignoreCase = true)
    }
    var isEditingDisplayName by remember(hasSavedCustomName) {
        mutableStateOf(!hasSavedCustomName)
    }
    var displayNameDraft by remember(localPlayerName) {
        mutableStateOf(
            if (localPlayerName.trim().equals("Player 1", ignoreCase = true)) "" else localPlayerName
        )
    }

    val connectedHostSeatCount = hostSeats.count { it.status == PeerSeatStatus.CONNECTED }
    val isLiveMatchSession = role != MultiplayerRole.SOLO &&
        lobbyRoomState?.phase == RoomPhase.IN_MATCH &&
        activeMatchState?.isMultiplayerMatch == true
    val hasActiveRoomSession = isLiveMatchSession ||
        isResumingMatch ||
        (role == MultiplayerRole.HOST && lobbyRoomState != null) ||
        connectedHostSeatCount > 0 ||
        (role == MultiplayerRole.GUEST && guestStatus != PeerSeatStatus.IDLE)

    BackHandler {
        when {
            isLiveMatchSession -> viewModel.returnToActiveMultiplayerMatch()
            hasActiveRoomSession -> viewModel.enterGameRoom()
            else -> viewModel.disconnectMultiplayerAndReturnHome()
        }
    }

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
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = ArenaIcons.People,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Multiplayer Lobby",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Connect with friends to enter a Game Room",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    FilledTonalButton(
                        onClick = viewModel::refreshFriendsOnlineStatus,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .height(34.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Refresh,
                            contentDescription = "Refresh Online Status",
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Scan", style = MaterialTheme.typography.labelMedium)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = { bottomBar?.invoke() }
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
                    onAccept = { viewModel.acceptIncomingInvite(currentInvite) },
                    onDismiss = viewModel::dismissIncomingInvite
                )
            }

            // Active Game Room Banner when a connection or resumed match is active
            if (hasActiveRoomSession) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = when {
                                    isLiveMatchSession ->
                                        "Live Match #${activeMatchState?.matchId.orEmpty()} in Progress"
                                    isResumingMatch ->
                                        "Reconnect Room #${activeMatchState?.matchId.orEmpty()}"
                                    else ->
                                        "Active Game Room ($transportLabel)"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (isLiveMatchSession) {
                                    "Jump straight back to the tabletop, or open the room to check seats."
                                } else {
                                    "Configure life, starting player, and decks inside the room."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        if (isLiveMatchSession) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = viewModel::enterGameRoom,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Text("Room", fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = viewModel::returnToActiveMultiplayerMatch,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text("Board →", fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        } else {
                            Button(
                                onClick = viewModel::enterGameRoom,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Enter Room →", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }

            // 1-Tap Reconnect Quick Banner if an online friend is already hosting one of your saved matches
            val savedMultiplayerMatches = remember(savedMatches) {
                savedMatches.filter { it.isMultiplayerMatch }
            }
            val liveReconnectMatch = remember(onlineFriends, savedMultiplayerMatches, hasActiveRoomSession, currentInvite) {
                if (hasActiveRoomSession) {
                    null
                } else {
                    val savedById = savedMultiplayerMatches.associateBy { it.matchId }
                    onlineFriends.values
                        .filter { peer ->
                            peer.isOnline &&
                                !peer.hostingResumedMatchId.isNullOrBlank() &&
                                peer.hostingResumedMatchId != currentInvite?.resumedMatchId &&
                                savedById.containsKey(peer.hostingResumedMatchId)
                        }
                        .sortedWith(
                            compareByDescending<FriendOnlineStatus> { it.hostingIsLiveInMatch }
                                .thenByDescending { it.hostingLastUpdatedMs }
                        )
                        .firstOrNull()
                        ?.let { peer -> peer to savedById.getValue(peer.hostingResumedMatchId!!) }
                }
            }
            if (liveReconnectMatch != null) {
                val (livePeer, liveSummary) = liveReconnectMatch
                val liveTurn = livePeer.hostingTurnNumber.takeIf { it > 0 } ?: liveSummary.turnNumber
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = if (livePeer.hostingIsLiveInMatch) {
                                    "${livePeer.displayName} is live in your match"
                                } else {
                                    "${livePeer.displayName} opened Resume Room"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            Text(
                                text = "Match #${liveSummary.matchId} • Turn $liveTurn — tap to jump right back in",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Button(
                            onClick = { viewModel.smartResumeMultiplayerMatch(liveSummary.matchId) },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Reconnect", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }

            // 1. Player Identity & Friend Code Hero Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color.Transparent,
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.40f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                )
                            )
                        )
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "YOUR PERMANENT FRIEND CODE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = localFriendCode.ifEmpty { "......" },
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = FontFamily.Monospace
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        FilledTonalButton(
                            onClick = {
                                if (localFriendCode.isNotEmpty()) {
                                    clipboardManager.setText(AnnotatedString(localFriendCode))
                                    copiedMyCode = true
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = if (copiedMyCode) ArenaIcons.Check else ArenaIcons.Copy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (copiedMyCode) "Copied!" else "Copy Code",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    if (isEditingDisplayName) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = displayNameDraft,
                                onValueChange = { displayNameDraft = it.take(28) },
                                label = { Text("Your Display Name") },
                                placeholder = { Text("Enter your name...") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    val cleaned = displayNameDraft.trim()
                                    if (cleaned.isNotEmpty()) {
                                        viewModel.onLocalPlayerDisplayNameChange(cleaned)
                                        isEditingDisplayName = false
                                    }
                                },
                                enabled = displayNameDraft.trim().isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Save Name", fontWeight = FontWeight.Bold)
                            }
                            if (hasSavedCustomName) {
                                TextButton(
                                    onClick = {
                                        displayNameDraft = localPlayerName
                                        isEditingDisplayName = false
                                    }
                                ) {
                                    Text("Cancel")
                                }
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "SAVED DISPLAY NAME",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = localPlayerName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        displayNameDraft = localPlayerName
                                        isEditingDisplayName = true
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Icon(
                                        imageVector = ArenaIcons.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Change Name", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }

                    Button(
                        onClick = if (isLiveMatchSession) {
                            viewModel::returnToActiveMultiplayerMatch
                        } else {
                            viewModel::enterGameRoom
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 46.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Bolt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                isLiveMatchSession ->
                                    "Return to Active Match (#${activeMatchState?.matchId.orEmpty()})"
                                hasActiveRoomSession ->
                                    "Open Active Game Room"
                                else ->
                                    "Create / Open Host Game Room (Invite Friends & Set Rules)"
                            },
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 2. Friends Directory Card (Friend Requests: Request, Sent, Confirm & Deny)
            val incomingReqCount = remember(savedFriends) {
                savedFriends.count { it.status == FriendRelationStatus.INCOMING_REQUEST }
            }
            val sentReqCount = remember(savedFriends) {
                savedFriends.count { it.status == FriendRelationStatus.SENT }
            }
            val confirmedCount = remember(savedFriends) {
                savedFriends.count { it.status == FriendRelationStatus.CONFIRMED }
            }

            ArenaSectionCard {
                ArenaSectionHeader(
                    title = buildString {
                        append("Friends ($confirmedCount)")
                        if (incomingReqCount > 0) append(" • $incomingReqCount Request(s)")
                        else if (sentReqCount > 0) append(" • $sentReqCount Sent")
                    },
                    subtitle = "Send friend requests by 6-char code • Confirm or deny incoming requests",
                    icon = ArenaIcons.People,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    trailing = {
                        OutlinedButton(
                            onClick = { showAddFriendForm = !showAddFriendForm },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text(
                                text = if (showAddFriendForm || savedFriends.isEmpty()) "Hide" else "+ Request Friend",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                )

                AnimatedVisibility(visible = showAddFriendForm || savedFriends.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = newFriendCodeInput,
                                    onValueChange = { newFriendCodeInput = it.uppercase().take(8) },
                                    label = { Text("Friend's 6-Char Code") },
                                    placeholder = { Text("K7M9P2") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        viewModel.addFriendByCode(rawCode = newFriendCodeInput)
                                        newFriendCodeInput = ""
                                        showAddFriendForm = false
                                    },
                                    enabled = newFriendCodeInput.trim().length >= 4,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Send Request", fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(
                                text = "Sends a friend request to their device. Once confirmed, their chosen display name syncs automatically.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (savedFriends.isEmpty()) {
                    Text(
                        text = "No friends or pending requests yet. Enter a friend's 6-character code above to send a friend request.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        savedFriends.forEach { friend ->
                            val onlineStatus = onlineFriends[friend.friendCode.uppercase()]
                            val connectedSeat = hostSeats.firstOrNull {
                                it.friendCode.equals(friend.friendCode, ignoreCase = true)
                            }
                            SavedFriendDirectoryRow(
                                friend = friend,
                                onlineStatus = onlineStatus,
                                seatState = connectedSeat,
                                onConfirmRequest = { viewModel.confirmFriendRequest(friend.friendCode) },
                                onDenyOrCancelRequest = { viewModel.denyOrCancelFriendRequest(friend.friendCode) },
                                onResendRequest = { viewModel.addFriendByCode(friend.friendCode) },
                                onRemove = { friendPendingRemoval = friend }
                            )
                        }
                    }
                }
            }

            // 3. Saved Multiplayer Matches Card
            ArenaSectionCard {
                ArenaSectionHeader(
                    title = "Saved Matches (${savedMultiplayerMatches.size})",
                    subtitle = if (savedMultiplayerMatches.isEmpty()) {
                        "Multiplayer matches auto-save after every game action"
                    } else {
                        "Tap Resume Match — whoever opens first hosts automatically, and friends reconnect in 1 tap"
                    },
                    icon = ArenaIcons.Refresh,
                    accentColor = MaterialTheme.colorScheme.tertiary
                )

                if (savedMultiplayerMatches.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No saved multiplayer matches yet. Start a P2P match in a Game Room — your board state is saved automatically so you can reconnect and resume anytime.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        savedMultiplayerMatches.forEach { summary ->
                            val localSeatId = remember(summary, localFriendCode, localPlayerName) {
                                MatchResumeCoordinator.resolveLocalSeatIdForSummary(
                                    seats = summary.playerSeats,
                                    localFriendCode = localFriendCode,
                                    localDisplayName = localPlayerName
                                )
                            }
                            val liveHostingPeer = remember(onlineFriends, summary.matchId) {
                                onlineFriends.values
                                    .filter { it.isOnline && it.hostingResumedMatchId == summary.matchId }
                                    .sortedByDescending { it.hostingIsLiveInMatch }
                                    .firstOrNull()
                            }
                            val matchingInvite = incomingInvite?.takeIf {
                                it.resumedMatchId == summary.matchId
                            }
                            SavedMultiplayerMatchRow(
                                summary = summary,
                                localSeatPlayerId = localSeatId,
                                liveHostName = matchingInvite?.hostDisplayName ?: liveHostingPeer?.displayName,
                                liveHostIsInMatch = matchingInvite?.hostIsLiveInMatch
                                    ?: liveHostingPeer?.hostingIsLiveInMatch
                                    ?: false,
                                isWaitingToJoin = waitingToJoinResumedMatchId == summary.matchId,
                                onSmartResume = { viewModel.smartResumeMultiplayerMatch(summary.matchId) },
                                onHostInstead = { viewModel.openSavedMatchInHostLobby(summary.matchId) },
                                onCancelWait = viewModel::cancelWaitingToJoinResumedMatch,
                                onDelete = { matchPendingDeletion = summary }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    val ambiguousMatch = pendingSeatSelectionMatch
    if (ambiguousMatch != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissPendingResumeSeatSelection,
            title = {
                Text(
                    text = "Confirm Your Seat",
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "This saved match (#${ambiguousMatch.matchId}) doesn't have persistent player codes saved yet. Select which seat is yours so boards and turn order stay accurate:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ambiguousMatch.players.forEachIndexed { idx, seat ->
                        OutlinedButton(
                            onClick = { viewModel.confirmPendingResumeSeatSelection(seat.playerId) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Seat ${idx + 1}: ${seat.name} (${seat.life} life)",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = viewModel::dismissPendingResumeSeatSelection) {
                    Text("Cancel")
                }
            }
        )
    }

    val pendingRemoveFriend = friendPendingRemoval
    if (pendingRemoveFriend != null) {
        val resolvedName = com.omnislate.app.data.persistence.FriendsRepository.pickBetterDisplayName(
            existing = pendingRemoveFriend.displayName,
            incoming = onlineFriends[pendingRemoveFriend.friendCode.uppercase()]?.displayName,
            fallback = pendingRemoveFriend.displayName
        )
        AlertDialog(
            onDismissRequest = { friendPendingRemoval = null },
            title = {
                Text(
                    text = "Remove \"$resolvedName\" from Friends?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Remove $resolvedName (${pendingRemoveFriend.friendCode}) from your friends list? You'll need to re-add their friend code to invite or reconnect with them later.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.removeSavedFriend(pendingRemoveFriend.friendCode)
                        friendPendingRemoval = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Remove Friend", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { friendPendingRemoval = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    val pendingDeleteMatch = matchPendingDeletion
    if (pendingDeleteMatch != null) {
        val playersLabel = pendingDeleteMatch.playerSeats
            .map { it.name }
            .ifEmpty { pendingDeleteMatch.playerNames }
            .joinToString(" vs. ")
        AlertDialog(
            onDismissRequest = { matchPendingDeletion = null },
            title = {
                Text(
                    text = "Delete Saved Match?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Permanently delete \"$playersLabel\" (Turn ${pendingDeleteMatch.turnNumber} • #${pendingDeleteMatch.matchId}) from your saved matches? This cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteSavedMatch(pendingDeleteMatch.matchId)
                        matchPendingDeletion = null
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
                    Text("Delete Match", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { matchPendingDeletion = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SavedFriendDirectoryRow(
    friend: SavedFriend,
    onlineStatus: FriendOnlineStatus?,
    seatState: PeerSeatState?,
    onConfirmRequest: () -> Unit,
    onDenyOrCancelRequest: () -> Unit,
    onResendRequest: () -> Unit,
    onRemove: () -> Unit
) {
    val isConnectedInSeat = seatState?.status == PeerSeatStatus.CONNECTED
    val isConnectingInSeat = seatState?.status == PeerSeatStatus.GATHERING_ICE ||
        seatState?.status == PeerSeatStatus.OFFER_READY ||
        seatState?.status == PeerSeatStatus.CONNECTING

    val statusText = when (friend.status) {
        FriendRelationStatus.INCOMING_REQUEST -> "Incoming Friend Request • Confirm or Deny"
        FriendRelationStatus.SENT -> "Request Sent • Waiting for confirmation"
        FriendRelationStatus.CONFIRMED -> when {
            isConnectedInSeat -> "Connected in Game Room"
            isConnectingInSeat -> "Connecting to Game Room..."
            onlineStatus?.isSameWifiLan == true -> "Online • Same Wi-Fi (Instant)"
            onlineStatus?.isOnline == true -> "Online • Ready"
            else -> "Offline • Code: ${friend.friendCode}"
        }
    }

    val statusColor = when (friend.status) {
        FriendRelationStatus.INCOMING_REQUEST -> MaterialTheme.colorScheme.primary
        FriendRelationStatus.SENT -> MaterialTheme.colorScheme.secondary
        FriendRelationStatus.CONFIRMED -> when {
            isConnectedInSeat || onlineStatus?.isOnline == true -> MaterialTheme.colorScheme.tertiary
            isConnectingInSeat -> MaterialTheme.colorScheme.secondary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    }

    val resolvedFriendName = com.omnislate.app.data.persistence.FriendsRepository.pickBetterDisplayName(
        existing = friend.displayName,
        incoming = onlineStatus?.displayName,
        fallback = friend.displayName
    )

    val avatarInitial = resolvedFriendName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (friend.status == FriendRelationStatus.INCOMING_REQUEST) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            width = 1.dp,
            color = when {
                friend.status == FriendRelationStatus.INCOMING_REQUEST ->
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                friend.status == FriendRelationStatus.SENT ->
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                isConnectedInSeat || onlineStatus?.isOnline == true ->
                    statusColor.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(statusColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = avatarInitial,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = statusColor
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = resolvedFriendName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = friend.friendCode,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            when (friend.status) {
                FriendRelationStatus.INCOMING_REQUEST -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onConfirmRequest,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Check,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Confirm", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onDenyOrCancelRequest,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Deny", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                FriendRelationStatus.SENT -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ArenaStatusPill(
                            text = "Sent",
                            color = MaterialTheme.colorScheme.secondary
                        )
                        OutlinedButton(
                            onClick = onResendRequest,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text("Resend", style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(
                            onClick = onDenyOrCancelRequest,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Close,
                                contentDescription = "Cancel Friend Request",
                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
                FriendRelationStatus.CONFIRMED -> {
                    ArenaStatusPill(
                        text = when {
                            isConnectedInSeat -> "In Room"
                            onlineStatus?.isOnline == true -> "Online"
                            else -> "Confirmed"
                        },
                        color = statusColor
                    )

                    Spacer(modifier = Modifier.width(4.dp))

                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Close,
                            contentDescription = "Remove Friend",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedMultiplayerMatchRow(
    summary: MatchSummary,
    localSeatPlayerId: String?,
    liveHostName: String?,
    liveHostIsInMatch: Boolean,
    isWaitingToJoin: Boolean,
    onSmartResume: () -> Unit,
    onHostInstead: () -> Unit,
    onCancelWait: () -> Unit,
    onDelete: () -> Unit
) {
    val formattedDate = remember(summary.lastUpdatedTimestamp) {
        SimpleDateFormat("MMM d, HH:mm", Locale.US)
            .format(Date(summary.lastUpdatedTimestamp))
    }
    val formattedPlayers = remember(summary.playerSeats, summary.playerNames, localSeatPlayerId) {
        if (summary.playerSeats.isNotEmpty()) {
            summary.playerSeats.joinToString(" vs. ") { seat ->
                if (seat.playerId == localSeatPlayerId) "${seat.name} (You)" else seat.name
            }
        } else {
            summary.playerNames.joinToString(" vs. ")
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (liveHostName != null || isWaitingToJoin) 1.5.dp else 1.dp,
            color = when {
                liveHostName != null -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.75f)
                isWaitingToJoin -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = formattedPlayers,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiary)
                        )
                        Text(
                            text = "Turn ${summary.turnNumber} • ${summary.currentPhase.label} • #${summary.matchId} • $formattedDate",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = ArenaIcons.Trash,
                        contentDescription = "Delete saved match",
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (liveHostName != null && !isWaitingToJoin) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ArenaStatusPill(
                        text = if (liveHostIsInMatch) "Live on Tabletop" else "Resume Room Open",
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Text(
                        text = "$liveHostName is ready — tap below to join",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isWaitingToJoin) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Reconnecting to Match #${summary.matchId}...",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onCancelWait,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text("Cancel", style = MaterialTheme.typography.labelMedium)
                            }
                            TextButton(
                                onClick = onHostInstead,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text("Host Instead", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            } else {
                Button(
                    onClick = onSmartResume,
                    colors = if (liveHostName != null) {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary
                        )
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                ) {
                    Icon(
                        imageVector = if (liveHostName != null) ArenaIcons.Bolt else ArenaIcons.Play,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (liveHostName != null) {
                            "Reconnect to $liveHostName"
                        } else {
                            "Resume Match"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

