package com.phaseshift.app.ui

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
import com.phaseshift.app.data.network.FriendOnlineStatus
import com.phaseshift.app.data.network.MultiplayerRole
import com.phaseshift.app.data.network.PeerSeatState
import com.phaseshift.app.data.network.PeerSeatStatus
import com.phaseshift.app.data.network.RoomPhase
import com.phaseshift.app.data.network.RoomSeatInfo
import com.phaseshift.app.data.network.StartingPlayerRule
import com.phaseshift.app.data.persistence.FriendRelationStatus
import com.phaseshift.app.data.persistence.MatchSummary
import com.phaseshift.app.data.persistence.SavedDeck
import com.phaseshift.app.data.persistence.SavedFriend
import com.phaseshift.app.domain.deck.DeckZone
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
    val savedMatches by viewModel.savedMatches.collectAsStateWithLifecycle()

    val isResumingMatch by viewModel.isResumingMultiplayerMatch.collectAsStateWithLifecycle()
    val activeMatchState by viewModel.activeMatchState.collectAsStateWithLifecycle()

    val hostSeats by viewModel.hostSeats.collectAsStateWithLifecycle()
    val guestStatus by viewModel.guestStatus.collectAsStateWithLifecycle()
    val guestAnswerCode by viewModel.guestAnswerCode.collectAsStateWithLifecycle()
    val guestError by viewModel.guestError.collectAsStateWithLifecycle()
    val transportLabel by viewModel.multiplayerTransportLabel.collectAsStateWithLifecycle()

    var newFriendCodeInput by remember { mutableStateOf("") }
    var copiedMyCode by remember { mutableStateOf(false) }
    var showAddFriendForm by remember { mutableStateOf(false) }
    var showManualSignalingFallback by remember { mutableStateOf(false) }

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
    val hasActiveRoomSession = isResumingMatch ||
        connectedHostSeatCount > 0 ||
        (role == MultiplayerRole.GUEST && guestStatus != PeerSeatStatus.IDLE)

    BackHandler {
        if (hasActiveRoomSession) {
            viewModel.enterGameRoom()
        } else {
            viewModel.disconnectMultiplayerAndReturnHome()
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
                                text = if (isResumingMatch) {
                                    "Reconnect Room #${activeMatchState?.matchId.orEmpty()}"
                                } else {
                                    "Active Game Room ($transportLabel)"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Configure life, starting player, and decks inside the room.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Button(
                            onClick = viewModel::enterGameRoom,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Enter Room →", fontWeight = FontWeight.ExtraBold)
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
                        onClick = viewModel::enterGameRoom,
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
                            text = if (hasActiveRoomSession) {
                                "Open Active Game Room"
                            } else {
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
                                onRemove = { viewModel.removeSavedFriend(friend.friendCode) }
                            )
                        }
                    }
                }
            }

            // 3. Saved Multiplayer Matches Card
            val savedMultiplayerMatches = remember(savedMatches) {
                savedMatches.filter { it.isMultiplayerMatch }
            }

            ArenaSectionCard {
                ArenaSectionHeader(
                    title = "Saved Matches (${savedMultiplayerMatches.size})",
                    subtitle = if (savedMultiplayerMatches.isEmpty()) {
                        "Multiplayer matches auto-save after every game action"
                    } else {
                        "${savedMultiplayerMatches.size} saved P2P game session${if (savedMultiplayerMatches.size == 1) "" else "s"} ready to resume"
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
                            SavedMultiplayerMatchRow(
                                summary = summary,
                                onResumeInRoom = { viewModel.openSavedMatchInHostLobby(summary.matchId) },
                                onDelete = { viewModel.deleteSavedMatch(summary.matchId) }
                            )
                        }
                    }
                }
            }

            // 4. Collapsible Manual Offline Signaling Fallback
            ArenaSectionCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Manual Offline Code Fallback",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Exchange ARENA1:... SDP codes manually without signaling",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = { showManualSignalingFallback = !showManualSignalingFallback }
                    ) {
                        Text(if (showManualSignalingFallback) "Hide" else "Show")
                    }
                }

                AnimatedVisibility(visible = showManualSignalingFallback) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        if (role == MultiplayerRole.HOST) {
                            hostSeats.forEach { seat ->
                                ManualHostSeatFallbackCard(
                                    seat = seat,
                                    onGenerateOffer = { viewModel.generateHostOfferForSeat(seat.seatPlayerId) },
                                    onCopyOffer = { code -> clipboardManager.setText(AnnotatedString(code)) },
                                    onReadClipboard = { clipboardManager.getText()?.text.orEmpty() },
                                    onAcceptAnswer = { ans ->
                                        viewModel.acceptGuestAnswerForSeat(seat.seatPlayerId, ans)
                                    }
                                )
                            }
                        } else {
                            ManualGuestFallbackCard(
                                answerCode = guestAnswerCode,
                                errorMessage = guestError,
                                onReadClipboard = { clipboardManager.getText()?.text.orEmpty() },
                                onCopyAnswer = { code -> clipboardManager.setText(AnnotatedString(code)) },
                                onAcceptHostOffer = viewModel::acceptHostOfferAndGenerateAnswer
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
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

    val resolvedFriendName = onlineStatus?.displayName?.trim()?.takeIf { it.isNotEmpty() }
        ?: friend.displayName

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
private fun ManualHostSeatFallbackCard(
    seat: PeerSeatState,
    onGenerateOffer: () -> Unit,
    onCopyOffer: (String) -> Unit,
    onReadClipboard: () -> String,
    onAcceptAnswer: (String) -> Unit
) {
    var answerInput by remember(seat.seatPlayerId) { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onGenerateOffer, modifier = Modifier.weight(1f)) {
                Text("Generate Offer (${seat.seatPlayerId})")
            }
            if (seat.offerCode != null) {
                FilledTonalButton(
                    onClick = { onCopyOffer(seat.offerCode) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Copy Offer Code")
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = answerInput,
                onValueChange = { answerInput = it },
                label = { Text("Paste Answer Code") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = { answerInput = onReadClipboard().trim() }) {
                Text("Paste")
            }
            Button(
                onClick = { onAcceptAnswer(answerInput) },
                enabled = answerInput.isNotBlank()
            ) {
                Text("Connect")
            }
        }
    }
}

@Composable
private fun ManualGuestFallbackCard(
    answerCode: String?,
    errorMessage: String?,
    onReadClipboard: () -> String,
    onCopyAnswer: (String) -> Unit,
    onAcceptHostOffer: (String) -> Unit
) {
    var offerInput by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!errorMessage.isNullOrBlank()) {
            Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelSmall
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = offerInput,
                onValueChange = { offerInput = it },
                label = { Text("Paste Host Offer Code") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = { offerInput = onReadClipboard().trim() }) {
                Text("Paste")
            }
            Button(
                onClick = { onAcceptHostOffer(offerInput) },
                enabled = offerInput.isNotBlank()
            ) {
                Text("Answer")
            }
        }
        if (answerCode != null) {
            FilledTonalButton(
                onClick = { onCopyAnswer(answerCode) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Copy Generated Answer Code")
            }
        }
    }
}

@Composable
private fun SavedMultiplayerMatchRow(
    summary: MatchSummary,
    onResumeInRoom: () -> Unit,
    onDelete: () -> Unit
) {
    val formattedDate = remember(summary.lastUpdatedTimestamp) {
        SimpleDateFormat("MMM d, HH:mm", Locale.US)
            .format(Date(summary.lastUpdatedTimestamp))
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                        text = summary.playerNames.joinToString(" vs. "),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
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
                            text = "Turn ${summary.turnNumber} • ${summary.currentPhase.label} • $formattedDate",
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

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArenaStatusPill(
                    text = "P2P Match",
                    color = MaterialTheme.colorScheme.secondary
                )
                Button(
                    onClick = onResumeInRoom,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(
                        imageVector = ArenaIcons.People,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reconnect & Resume in Room", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

