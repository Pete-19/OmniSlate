package com.omnislate.app.ui.session

import com.omnislate.app.data.network.IncomingGuestSeatResolution
import com.omnislate.app.data.network.LobbyRoomState
import com.omnislate.app.data.network.MatchResumeCoordinator
import com.omnislate.app.data.network.MultiplayerRole
import com.omnislate.app.data.network.NetworkEnvelope
import com.omnislate.app.data.network.PeerSeatStatus
import com.omnislate.app.data.network.PublicDeckSummary
import com.omnislate.app.data.network.ResumeSeatVerification
import com.omnislate.app.data.network.RoomChatMessage
import com.omnislate.app.data.network.RoomPhase
import com.omnislate.app.data.network.RoomSeatInfo
import com.omnislate.app.data.network.StartingPlayerRule
import com.omnislate.app.data.network.WebRtcMultiplayerManager
import com.omnislate.app.data.persistence.FriendsRepository
import com.omnislate.app.data.persistence.MatchPersistenceRepository
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.MatchState
import com.omnislate.app.ui.AppDestination
import com.omnislate.app.ui.deck.DeckLibrary
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class LobbyController(
    private val scope: CoroutineScope,
    private val persistenceRepository: MatchPersistenceRepository,
    private val multiplayerManager: WebRtcMultiplayerManager,
    private val board: MatchController,
    private val friends: FriendController,
    private val decks: DeckLibrary,
    private val cardFactory: MatchCardFactory,
    defaultStartingLife: Int,
    private val destination: MutableStateFlow<AppDestination>,
    private val closeLocalRoomAndReturnToLobby: () -> Unit,
    private val updateLocalTabletopPresence: (Boolean) -> Unit
) {
    private val multiplayerRole = multiplayerManager.role
    private val localSeatPlayerId = multiplayerManager.localSeatPlayerId
    private val localFriendCode = multiplayerManager.localFriendCode
    private val hostSeats = multiplayerManager.hostSeats

    private val guestRoomDecks = ConcurrentHashMap<String, List<CardInstance>>()
    private val guestRoomSeatMeta = ConcurrentHashMap<String, RoomSeatInfo>()
    private val resumeSeatVerifications = ConcurrentHashMap<String, ResumeSeatVerification>()
    private val resumeSeatReportedMeta = ConcurrentHashMap<String, Triple<Long?, Int?, Long?>>()
    var resumeConflictMessage: String? = null
    var activeResumeTargetMatchId: String? = null
    private var sentResumeHandshakeForRoomId: String? = null

    private val _lobbyRoomState = MutableStateFlow<LobbyRoomState?>(null)
    val lobbyRoomState: StateFlow<LobbyRoomState?> = _lobbyRoomState.asStateFlow()

    private val _soloChatMessages = MutableStateFlow<List<RoomChatMessage>>(emptyList())
    val matchChatMessages: StateFlow<List<RoomChatMessage>> = combine(
        _lobbyRoomState,
        _soloChatMessages
    ) { room, soloMsgs ->
        room?.chatLog ?: soloMsgs
    }.stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _isLocalGuestReady = MutableStateFlow(false)
    val isLocalGuestReady: StateFlow<Boolean> = _isLocalGuestReady.asStateFlow()

    private val _localPublicDeckSummary = MutableStateFlow<PublicDeckSummary?>(null)
    val localPublicDeckSummary: StateFlow<PublicDeckSummary?> = _localPublicDeckSummary.asStateFlow()

    private val _incomingRoomMessagePopup = MutableStateFlow<RoomChatMessage?>(null)
    val incomingRoomMessagePopup: StateFlow<RoomChatMessage?> = _incomingRoomMessagePopup.asStateFlow()
    private val seenRoomMessageIds = mutableSetOf<String>()
    private var roomMessagePopupDismissJob: Job? = null

    private var hostHighRollResult: Int? = null

    var roomEverHadConnectedGuests: Boolean = false

    fun dismissIncomingRoomMessagePopup() {
        roomMessagePopupDismissJob?.cancel()
        _incomingRoomMessagePopup.value = null
    }

    private fun triggerIncomingRoomMessagePopup(message: RoomChatMessage) {
        _incomingRoomMessagePopup.value = message
        roomMessagePopupDismissJob?.cancel()
        roomMessagePopupDismissJob = scope.launch {
            delay(4_500L)
            if (_incomingRoomMessagePopup.value?.id == message.id) {
                _incomingRoomMessagePopup.value = null
            }
        }
    }

    private val _lobbyStartingLife = MutableStateFlow(defaultStartingLife)
    val lobbyStartingLife: StateFlow<Int> = _lobbyStartingLife.asStateFlow()

    private val _isResumingMultiplayerMatch = MutableStateFlow(false)
    val isResumingMultiplayerMatch: StateFlow<Boolean> = _isResumingMultiplayerMatch.asStateFlow()

    fun onLobbyStartingLifeChange(startingLife: Int) {
        updateRoomStartingLife(startingLife)
    }

    fun updateRoomStartingLife(startingLife: Int) {
        val clamped = startingLife.coerceIn(1, 999)
        _lobbyStartingLife.value = clamped
        if (multiplayerRole.value == MultiplayerRole.HOST) {
            _lobbyRoomState.update { current ->
                current?.copy(startingLife = clamped, updatedTimestamp = System.currentTimeMillis())
            }
            scope.launch { rebuildAndBroadcastHostRoomState() }
        }
    }

    fun updateRoomStartingHandSize(handSize: Int) {
        val clamped = handSize.coerceIn(0, 15)
        if (multiplayerRole.value == MultiplayerRole.HOST) {
            _lobbyRoomState.update { current ->
                current?.copy(startingHandSize = clamped, updatedTimestamp = System.currentTimeMillis())
            }
            scope.launch { rebuildAndBroadcastHostRoomState() }
        }
    }

    fun updateRoomStartingPlayer(
        rule: StartingPlayerRule,
        designatedSeatId: String? = null
    ) {
        if (multiplayerRole.value == MultiplayerRole.HOST) {
            _lobbyRoomState.update { current ->
                current?.copy(
                    startingPlayerRule = rule,
                    designatedFirstPlayerId = designatedSeatId,
                    updatedTimestamp = System.currentTimeMillis()
                )
            }
            scope.launch { rebuildAndBroadcastHostRoomState() }
        }
    }

    fun toggleRoomOpenDecklists() {
        if (multiplayerRole.value == MultiplayerRole.HOST) {
            _lobbyRoomState.update { current ->
                current?.copy(
                    openDecklists = !current.openDecklists,
                    updatedTimestamp = System.currentTimeMillis()
                )
            }
            scope.launch { rebuildAndBroadcastHostRoomState() }
        }
    }

    fun toggleRoomAllowUndo() {
        if (multiplayerRole.value == MultiplayerRole.HOST) {
            _lobbyRoomState.update { current ->
                current?.copy(
                    allowUndo = !current.allowUndo,
                    updatedTimestamp = System.currentTimeMillis()
                )
            }
            scope.launch { rebuildAndBroadcastHostRoomState() }
        }
    }

    fun toggleRoomAllowUndoDuringOtherTurns() {
        if (multiplayerRole.value == MultiplayerRole.HOST) {
            _lobbyRoomState.update { current ->
                current?.copy(
                    allowUndoDuringOtherTurns = !current.allowUndoDuringOtherTurns,
                    updatedTimestamp = System.currentTimeMillis()
                )
            }
            scope.launch { rebuildAndBroadcastHostRoomState() }
        }
    }

    fun toggleLocalGuestReady() {
        if (multiplayerRole.value != MultiplayerRole.GUEST) return
        val nextReady = !_isLocalGuestReady.value
        _isLocalGuestReady.value = nextReady
        scope.launch {
            sendLocalGuestDeckAndRoomStatusToHost(updateDeck = false)
        }
    }

    fun rollHighDieInRoom() {
        val roll = Random.nextInt(1, 21)
        when (multiplayerRole.value) {
            MultiplayerRole.HOST -> {
                hostHighRollResult = roll
                val sender = friends.localPlayerDisplayName.value.trim().ifEmpty { "Host" }
                appendRoomChatOnHost(
                    senderName = sender,
                    text = "🎲 Rolled d20 → $roll",
                    isSystemEvent = true,
                    senderSeatId = localSeatPlayerId.value
                )
                scope.launch { rebuildAndBroadcastHostRoomState() }
            }
            MultiplayerRole.GUEST -> {
                scope.launch {
                    sendLocalGuestDeckAndRoomStatusToHost(
                        updateDeck = false,
                        rollResult = roll
                    )
                }
            }
            MultiplayerRole.SOLO -> Unit
        }
    }

    fun sendRoomChatMessage(rawText: String) {
        val trimmed = rawText.trim().take(180)
        if (trimmed.isEmpty()) return
        when (multiplayerRole.value) {
            MultiplayerRole.HOST -> {
                val sender = friends.localPlayerDisplayName.value.trim().ifEmpty { "Host" }
                appendRoomChatOnHost(
                    senderName = sender,
                    text = trimmed,
                    isSystemEvent = false,
                    senderSeatId = localSeatPlayerId.value
                )
                scope.launch { rebuildAndBroadcastHostRoomState() }
            }
            MultiplayerRole.GUEST -> {
                scope.launch {
                    sendLocalGuestDeckAndRoomStatusToHost(
                        updateDeck = false,
                        chatMessage = trimmed
                    )
                }
            }
            MultiplayerRole.SOLO -> {
                val sender = board.current?.playerById(localSeatPlayerId.value)?.name
                    ?: friends.localPlayerDisplayName.value.trim().ifEmpty { "You" }
                val entry = RoomChatMessage(
                    id = UUID.randomUUID().toString(),
                    senderName = sender,
                    text = trimmed,
                    isSystemEvent = false,
                    senderSeatId = localSeatPlayerId.value,
                    matchElapsedSeconds = board.matchElapsedSeconds.value
                )
                _soloChatMessages.update { (it + entry).takeLast(60) }
            }
        }
    }

    fun appendRoomChatOnHost(
        senderName: String,
        text: String,
        isSystemEvent: Boolean,
        senderSeatId: String? = null,
        matchElapsedSeconds: Long? = if (
            _lobbyRoomState.value?.phase == RoomPhase.IN_MATCH ||
            destination.value == AppDestination.TABLETOP
        ) {
            board.matchElapsedSeconds.value
        } else {
            null
        }
    ) {
        val entry = RoomChatMessage(
            id = UUID.randomUUID().toString(),
            senderName = senderName,
            text = text,
            isSystemEvent = isSystemEvent,
            senderSeatId = senderSeatId,
            matchElapsedSeconds = matchElapsedSeconds
        )
        seenRoomMessageIds.add(entry.id)
        if (senderSeatId != null &&
            senderSeatId != localSeatPlayerId.value &&
            !senderName.equals("Room", ignoreCase = true)
        ) {
            triggerIncomingRoomMessagePopup(entry)
        }
        _lobbyRoomState.update { current ->
            val base = current ?: LobbyRoomState(
                roomId = "room_${localFriendCode.value.ifEmpty { "host" }}",
                hostSeatPlayerId = localSeatPlayerId.value
            )
            base.copy(
                chatLog = (base.chatLog + entry).takeLast(40),
                updatedTimestamp = System.currentTimeMillis()
            )
        }
    }

    fun addRoomGuestSeat() {
        if (multiplayerRole.value == MultiplayerRole.GUEST) return
        val added = multiplayerManager.addGuestSeat() ?: return
        scope.launch {
            appendRoomChatOnHost(
                senderName = "Room",
                text = "➕ Added open seat (${added.seatName.substringBefore(" (")}).",
                isSystemEvent = true
            )
            rebuildAndBroadcastHostRoomState()
        }
    }

    fun removeOrKickRoomGuestSeat(seatPlayerId: String) {
        if (multiplayerRole.value == MultiplayerRole.GUEST || seatPlayerId == localSeatPlayerId.value) return
        val kickedName = guestRoomSeatMeta[seatPlayerId]?.displayName
        guestRoomDecks.remove(seatPlayerId)
        guestRoomSeatMeta.remove(seatPlayerId)
        resumeSeatVerifications.remove(seatPlayerId)
        resumeSeatReportedMeta.remove(seatPlayerId)
        board.removeGuestSeat(seatPlayerId)
        if (hostSeats.value.size > 1) {
            multiplayerManager.removeGuestSeat(seatPlayerId)
        } else {
            multiplayerManager.clearHostGuestSeat(seatPlayerId)
        }
        scope.launch {
            if (!kickedName.isNullOrBlank()) {
                appendRoomChatOnHost(
                    senderName = "Room",
                    text = "🚫 Removed $kickedName from the room.",
                    isSystemEvent = true
                )
            }
            rebuildAndBroadcastHostRoomState()
        }
    }

    fun moveRoomSeatOrder(seatPlayerId: String, delta: Int) {
        if (multiplayerRole.value == MultiplayerRole.GUEST || seatPlayerId == localSeatPlayerId.value) return
        val currentIds = hostSeats.value.map { it.seatPlayerId }.toMutableList()
        val idx = currentIds.indexOf(seatPlayerId)
        if (idx < 0) return
        val targetIdx = (idx + delta).coerceIn(0, currentIds.lastIndex)
        if (targetIdx == idx) return
        val item = currentIds.removeAt(idx)
        currentIds.add(targetIdx, item)
        multiplayerManager.reorderGuestSeats(currentIds)
        scope.launch { rebuildAndBroadcastHostRoomState() }
    }

    fun shuffleRoomSeatOrder() {
        if (multiplayerRole.value == MultiplayerRole.GUEST) return
        val currentIds = hostSeats.value.map { it.seatPlayerId }
        if (currentIds.size < 2) return
        multiplayerManager.reorderGuestSeats(currentIds.shuffled())
        scope.launch {
            appendRoomChatOnHost(
                senderName = "Room",
                text = "🔀 Shuffled pod turn order.",
                isSystemEvent = true
            )
            rebuildAndBroadcastHostRoomState()
        }
    }

    fun returnAllPlayersToPostMatchRoom() {
        if (multiplayerRole.value != MultiplayerRole.HOST) return
        scope.launch {
            val match = board.current
            val prevRoom = _lobbyRoomState.value ?: LobbyRoomState(
                roomId = multiplayerManager.currentRoomId() ?: "room_${localFriendCode.value.ifEmpty { "host" }}",
                startingLife = _lobbyStartingLife.value
            )

            // Manual-only elimination: only players who explicitly conceded count as eliminated
            // (never auto-eliminate on life <= 0, poison >= 10, or 21 cmd dmg due to Platinum Angel, etc.)
            var winnerId: String? = null
            var loserId: String? = null
            if (match != null && match.players.size >= 2) {
                val eliminatedIds = match.concededPlayerIds
                val survivors = match.players.filter { it.playerId !in eliminatedIds }
                if (eliminatedIds.isNotEmpty() && survivors.size == 1) {
                    winnerId = survivors.first().playerId
                    loserId = match.eliminationOrder.firstOrNull { it in eliminatedIds }
                        ?: eliminatedIds.firstOrNull()
                }
            }

            val updatedWins = prevRoom.winCountsBySeat.toMutableMap()
            var nextGamesPlayed = prevRoom.gamesPlayed
            if (winnerId != null) {
                updatedWins[winnerId] = (updatedWins[winnerId] ?: 0) + 1
                nextGamesPlayed += 1
            }

            // Reset Guest Ready & rolls for the next game
            hostHighRollResult = null
            guestRoomSeatMeta.replaceAll { _, info ->
                info.copy(isReady = false, highRollResult = null)
            }

            val postMatchRule = if (loserId != null) {
                StartingPlayerRule.LAST_LOSER
            } else {
                prevRoom.startingPlayerRule
            }

            val winnerAnnouncement = winnerId?.let { wid ->
                val wName = match?.playerById(wid)?.name ?: wid
                RoomChatMessage(
                    id = UUID.randomUUID().toString(),
                    senderName = "Room",
                    text = "🏆 Game $nextGamesPlayed complete — $wName won! Ready up or swap decks for the next game.",
                    isSystemEvent = true,
                    matchElapsedSeconds = board.matchElapsedSeconds.value
                )
            }

            _lobbyRoomState.value = prevRoom.copy(
                phase = RoomPhase.POST_MATCH,
                gamesPlayed = nextGamesPlayed,
                winCountsBySeat = updatedWins,
                lastWinnerSeatId = winnerId ?: prevRoom.lastWinnerSeatId,
                lastLoserSeatId = loserId ?: prevRoom.lastLoserSeatId,
                startingPlayerRule = postMatchRule,
                designatedFirstPlayerId = loserId ?: prevRoom.designatedFirstPlayerId,
                chatLog = if (winnerAnnouncement != null) {
                    (prevRoom.chatLog + winnerAnnouncement).takeLast(40)
                } else {
                    prevRoom.chatLog
                },
                resumedMatchId = null,
                resumeWarningMessage = null,
                updatedTimestamp = System.currentTimeMillis()
            )

            _isResumingMultiplayerMatch.value = false
            multiplayerManager.updateLiveHostedMatchMetadata(null, isLiveInMatch = false)
            updateLocalTabletopPresence(false)
            destination.value = AppDestination.GAME_ROOM
            rebuildAndBroadcastHostRoomState(returnToRoomScreen = true)
        }
    }

    suspend fun refreshLocalDeckSummaryAndSyncRoom(deckChanged: Boolean) {
        val parsed = decks.deckParseResult.value
        val summary = if (parsed == null && decks.sessionSideboardEntries.value.isEmpty()) {
            null
        } else {
            val pool = buildLocalSessionCardPool(localSeatPlayerId.value)
            if (pool.isEmpty()) {
                null
            } else {
                val formatLbl = if (decks.selectedCommanderName.value != null ||
                    pool.any { it.zone == GameZone.COMMAND }
                ) {
                    "Commander"
                } else {
                    parsed?.detectedFormat?.displayName ?: "Constructed"
                }
                PublicDeckSummary.fromCardPool(
                    deckName = decks.deckNameInput.value.ifBlank { parsed?.deckName ?: "Loaded Deck" },
                    formatLabel = formatLbl,
                    cards = pool
                )
            }
        }
        _localPublicDeckSummary.value = summary

        when (multiplayerRole.value) {
            MultiplayerRole.HOST -> {
                if (_lobbyRoomState.value != null) {
                    rebuildAndBroadcastHostRoomState()
                }
            }
            MultiplayerRole.GUEST -> {
                if (deckChanged) {
                    _isLocalGuestReady.value = false
                }
                sendLocalGuestDeckAndRoomStatusToHost(updateDeck = deckChanged)
            }
            MultiplayerRole.SOLO -> Unit
        }
    }

    suspend fun sendLocalGuestDeckAndRoomStatusToHost(
        updateDeck: Boolean,
        rollResult: Int? = null,
        chatMessage: String? = null
    ) {
        if (multiplayerRole.value != MultiplayerRole.GUEST) return
        val seatId = localSeatPlayerId.value
        val resumedMatchId = _lobbyRoomState.value?.resumedMatchId ?: activeResumeTargetMatchId
        val isResumingRoom = !resumedMatchId.isNullOrBlank() || _isResumingMultiplayerMatch.value

        val localSavedResumeCopy = if (isResumingRoom && !resumedMatchId.isNullOrBlank()) {
            persistenceRepository.loadMatch(resumedMatchId)
        } else {
            null
        }

        val effectiveUpdateDeck = updateDeck && !isResumingRoom
        val cards = if (effectiveUpdateDeck) buildLocalSessionCardPool(seatId) else emptyList()
        val summary = if (effectiveUpdateDeck && cards.isNotEmpty()) {
            val formatLbl = if (decks.selectedCommanderName.value != null ||
                cards.any { it.zone == GameZone.COMMAND }
            ) {
                "Commander"
            } else {
                decks.deckParseResult.value?.detectedFormat?.displayName ?: "Constructed"
            }
            PublicDeckSummary.fromCardPool(
                deckName = decks.deckNameInput.value.ifBlank { "Guest Deck" },
                formatLabel = formatLbl,
                cards = cards
            ).also { _localPublicDeckSummary.value = it }
        } else if (!isResumingRoom) {
            _localPublicDeckSummary.value
        } else {
            null
        }

        multiplayerManager.sendGuestRoomUpdateToHost(
            NetworkEnvelope.GuestRoomUpdate(
                senderPlayerId = seatId,
                displayName = friends.localPlayerDisplayName.value.trim().ifEmpty { "Guest" },
                isReady = if (isResumingRoom) true else _isLocalGuestReady.value,
                deckSummary = summary,
                deckCards = cards,
                updateDeck = effectiveUpdateDeck,
                rollResult = rollResult,
                chatMessage = chatMessage,
                senderFriendCode = localFriendCode.value.takeIf { it.isNotEmpty() },
                localSavedMatchId = localSavedResumeCopy?.matchId,
                localSavedStateVersion = localSavedResumeCopy?.stateVersion,
                localSavedTurnNumber = localSavedResumeCopy?.turnNumber,
                localSavedTimestamp = localSavedResumeCopy?.lastUpdatedTimestamp
            )
        )
    }

    fun handleIncomingGuestRoomUpdateOnHost(
        seatId: String,
        senderFriendCode: String?,
        update: NetworkEnvelope.GuestRoomUpdate
    ) {
        scope.launch {
            val guestDisplay = update.displayName.trim().ifEmpty { "Guest" }
            val effectiveCode = (senderFriendCode ?: update.senderFriendCode)
                ?.let { FriendsRepository.normalizeFriendCode(it) }
                ?.takeIf { it.isNotEmpty() }

            if (update.leaveRoom) {
                val preserveHostRoom = MatchResumeCoordinator.shouldPreserveHostRoomOnGuestDisconnect(
                    roomPhase = _lobbyRoomState.value?.phase,
                    isResumingMatch = _isResumingMultiplayerMatch.value
                )
                if (!preserveHostRoom) {
                    guestRoomDecks.remove(seatId)
                    guestRoomSeatMeta.remove(seatId)
                    board.removeGuestSeat(seatId)
                }
                resumeSeatVerifications.remove(seatId)
                resumeSeatReportedMeta.remove(seatId)
                appendRoomChatOnHost(
                    senderName = "Room",
                    text = if (preserveHostRoom) {
                        "👋 $guestDisplay left the match (seat preserved for reconnect)."
                    } else {
                        "👋 $guestDisplay left the room."
                    },
                    isSystemEvent = true
                )
                val remainingConnected = hostSeats.value.count {
                    it.seatPlayerId != seatId && it.status == PeerSeatStatus.CONNECTED
                }
                if (!preserveHostRoom && hostSeats.value.size > 1) {
                    multiplayerManager.removeGuestSeat(seatId)
                }
                if (remainingConnected == 0 && !preserveHostRoom) {
                    closeLocalRoomAndReturnToLobby()
                } else {
                    rebuildAndBroadcastHostRoomState()
                }
                return@launch
            }

            roomEverHadConnectedGuests = true

            // If Host is already live IN_MATCH on Tabletop and a Guest reconnects via GuestRoomUpdate,
            // verify their seat and immediately push the authoritative board snapshot so they drop straight in!
            val liveMatchInProgress = if (_lobbyRoomState.value?.phase == RoomPhase.IN_MATCH) {
                board.current
            } else {
                null
            }
            if (liveMatchInProgress != null) {
                val hostSeatId = localSeatPlayerId.value
                val assignedBySeat = hostSeats.value
                    .filter { it.status == PeerSeatStatus.CONNECTED && !it.friendCode.isNullOrBlank() }
                    .associate { it.seatPlayerId to it.friendCode!! }
                val resolvedSeat = when (
                    val res = MatchResumeCoordinator.resolveIncomingGuestSeat(
                        matchState = liveMatchInProgress,
                        hostSeatPlayerId = hostSeatId,
                        hostFriendCode = localFriendCode.value,
                        guestFriendCode = effectiveCode,
                        guestDisplayName = guestDisplay,
                        claimedSeatId = seatId,
                        assignedFriendCodesBySeat = assignedBySeat
                    )
                ) {
                    is IncomingGuestSeatResolution.Assigned -> res.seat.playerId
                    is IncomingGuestSeatResolution.Rejected -> seatId
                }
                multiplayerManager.confirmVerifiedResumedGuestSeat(
                    seatPlayerId = resolvedSeat,
                    friendCode = effectiveCode,
                    displayName = guestDisplay
                )
                multiplayerManager.broadcastStateSnapshot(
                    matchState = liveMatchInProgress,
                    lastAckedClientActionIds = board.acknowledgedActions(),
                    targetSeatIdOnly = resolvedSeat,
                    undoDepth = board.currentUndoDepth()
                )
            }

            // Resumed-match handshake verification: enforce distinct persistent identity & check save freshness
            val activeResumedMatch = if (_isResumingMultiplayerMatch.value) board.current else null
            var targetSeatId = seatId
            if (activeResumedMatch != null) {
                val hostSeatId = localSeatPlayerId.value
                val assignedBySeat = hostSeats.value
                    .filter { it.status == PeerSeatStatus.CONNECTED && !it.friendCode.isNullOrBlank() }
                    .associate { it.seatPlayerId to it.friendCode!! }

                when (
                    val res = MatchResumeCoordinator.resolveIncomingGuestSeat(
                        matchState = activeResumedMatch,
                        hostSeatPlayerId = hostSeatId,
                        hostFriendCode = localFriendCode.value,
                        guestFriendCode = effectiveCode,
                        guestDisplayName = guestDisplay,
                        claimedSeatId = seatId,
                        assignedFriendCodesBySeat = assignedBySeat
                    )
                ) {
                    is IncomingGuestSeatResolution.Rejected -> {
                        resumeConflictMessage = res.reason
                        appendRoomChatOnHost(
                            senderName = "Room",
                            text = "⛔ ${res.reason}",
                            isSystemEvent = true
                        )
                        rebuildAndBroadcastHostRoomState()
                        return@launch
                    }
                    is IncomingGuestSeatResolution.Assigned -> {
                        targetSeatId = res.seat.playerId
                        resumeConflictMessage = null
                        multiplayerManager.confirmVerifiedResumedGuestSeat(
                            seatPlayerId = targetSeatId,
                            friendCode = effectiveCode ?: res.seat.friendCode,
                            displayName = guestDisplay
                        )
                        // Upgrade legacy save player friendCode in-memory if missing
                        if (!effectiveCode.isNullOrBlank() && res.seat.friendCode.isNullOrBlank()) {
                            board.recordSeatIdentity(targetSeatId, effectiveCode)
                        }

                        val verification = MatchResumeCoordinator.evaluateResumeHandshake(
                            hostMatchId = activeResumedMatch.matchId,
                            hostVersion = activeResumedMatch.stateVersion,
                            hostTurn = activeResumedMatch.turnNumber,
                            hostTimestamp = activeResumedMatch.lastUpdatedTimestamp,
                            guestMatchId = update.localSavedMatchId,
                            guestVersion = update.localSavedStateVersion,
                            guestTurn = update.localSavedTurnNumber,
                            guestTimestamp = update.localSavedTimestamp
                        )
                        val prevVerification = resumeSeatVerifications.put(targetSeatId, verification)
                        resumeSeatReportedMeta[targetSeatId] = Triple(
                            update.localSavedStateVersion,
                            update.localSavedTurnNumber,
                            update.localSavedTimestamp
                        )
                        if (prevVerification != verification) {
                            when (verification) {
                                ResumeSeatVerification.GUEST_NEWER -> {
                                    val gTurn = update.localSavedTurnNumber ?: activeResumedMatch.turnNumber
                                    appendRoomChatOnHost(
                                        senderName = "Room",
                                        text = "⚠️ $guestDisplay has a newer local save (Turn $gTurn vs Host Turn ${activeResumedMatch.turnNumber}). Let $guestDisplay host to keep the newer board, or resume with Host's save.",
                                        isSystemEvent = true
                                    )
                                }
                                ResumeSeatVerification.MATCH_MISMATCH -> {
                                    appendRoomChatOnHost(
                                        senderName = "Room",
                                        text = "⚠️ $guestDisplay reported a different saved match ID (${update.localSavedMatchId}).",
                                        isSystemEvent = true
                                    )
                                }
                                ResumeSeatVerification.VERIFIED -> {
                                    appendRoomChatOnHost(
                                        senderName = "Room",
                                        text = "✓ $guestDisplay verified for ${res.seat.name} (Match #${activeResumedMatch.matchId}).",
                                        isSystemEvent = true
                                    )
                                }
                                else -> Unit
                            }
                        }
                    }
                }
            }

            if (update.updateDeck && activeResumedMatch == null) {
                if (update.deckCards.isNotEmpty()) {
                    guestRoomDecks[targetSeatId] = update.deckCards.map {
                        it.copy(ownerId = targetSeatId, controllerId = targetSeatId)
                    }
                } else {
                    guestRoomDecks.remove(targetSeatId)
                }
            }
            val prev = guestRoomSeatMeta[targetSeatId]
            val newRoll = update.rollResult ?: prev?.highRollResult
            val hostSeat = hostSeats.value.firstOrNull { it.seatPlayerId == targetSeatId }
            val verification = resumeSeatVerifications[targetSeatId] ?: ResumeSeatVerification.NONE
            val reported = resumeSeatReportedMeta[targetSeatId]
            guestRoomSeatMeta[targetSeatId] = RoomSeatInfo(
                seatPlayerId = targetSeatId,
                displayName = update.displayName.trim().ifEmpty { prev?.displayName ?: "Guest" },
                friendCode = effectiveCode ?: hostSeat?.friendCode ?: prev?.friendCode,
                isHost = false,
                isConnected = true,
                isReady = if (activeResumedMatch != null) {
                    verification != ResumeSeatVerification.MATCH_MISMATCH &&
                        verification != ResumeSeatVerification.IDENTITY_CONFLICT
                } else {
                    update.isReady
                },
                highRollResult = newRoll,
                deckSummary = update.deckSummary ?: prev?.deckSummary,
                transportLabel = hostSeat?.transportType?.label,
                resumeVerification = verification,
                reportedSaveVersion = reported?.first,
                reportedSaveTurn = reported?.second,
                reportedSaveTimestamp = reported?.third
            )

            if (update.rollResult != null) {
                appendRoomChatOnHost(
                    senderName = guestDisplay,
                    text = "🎲 Rolled d20 → ${update.rollResult}",
                    isSystemEvent = true,
                    senderSeatId = targetSeatId
                )
            }
            val chatMsg = update.chatMessage
            if (!chatMsg.isNullOrBlank()) {
                appendRoomChatOnHost(
                    senderName = guestDisplay,
                    text = chatMsg.take(180),
                    isSystemEvent = false,
                    senderSeatId = targetSeatId
                )
            }
            rebuildAndBroadcastHostRoomState()
            if (destination.value == AppDestination.MULTIPLAYER_LOBBY &&
                _lobbyRoomState.value?.phase != RoomPhase.IN_MATCH
            ) {
                destination.value = AppDestination.GAME_ROOM
            }
        }
    }

    suspend fun rebuildAndBroadcastHostRoomState(returnToRoomScreen: Boolean = false) {
        if (multiplayerRole.value != MultiplayerRole.HOST) return
        val hostSeatId = localSeatPlayerId.value
        val base = _lobbyRoomState.value ?: LobbyRoomState(
            roomId = multiplayerManager.currentRoomId() ?: "room_${localFriendCode.value.ifEmpty { "host" }}",
            startingLife = _lobbyStartingLife.value,
            hostSeatPlayerId = hostSeatId
        )

        val resumedMatch = if (_isResumingMultiplayerMatch.value || base.phase == RoomPhase.IN_MATCH) {
            board.current?.takeIf { it.isMultiplayerMatch }
        } else {
            null
        }
        if (resumedMatch != null) {
            // Preserve the EXACT original clockwise MatchState.players order across host-swaps!
            val peerSeatById = hostSeats.value.associateBy { it.seatPlayerId }
            val orderedSeats = resumedMatch.players.mapIndexed { idx, player ->
                val isHost = player.playerId == hostSeatId
                if (isHost) {
                    RoomSeatInfo(
                        seatPlayerId = player.playerId,
                        displayName = friends.localPlayerDisplayName.value.trim().ifEmpty { player.name },
                        friendCode = localFriendCode.value.ifEmpty { player.friendCode },
                        isHost = true,
                        isConnected = true,
                        isReady = true,
                        highRollResult = hostHighRollResult,
                        transportLabel = "Host",
                        seatColorIndex = player.seatColorIndex.takeIf { it in 0..3 } ?: (idx % 4),
                        resumeVerification = ResumeSeatVerification.VERIFIED,
                        reportedSaveVersion = resumedMatch.stateVersion,
                        reportedSaveTurn = resumedMatch.turnNumber,
                        reportedSaveTimestamp = resumedMatch.lastUpdatedTimestamp
                    )
                } else {
                    val peerSeat = peerSeatById[player.playerId]
                    val meta = guestRoomSeatMeta[player.playerId]
                    val connected = peerSeat?.status == PeerSeatStatus.CONNECTED
                    val verification = if (connected) {
                        resumeSeatVerifications[player.playerId] ?: ResumeSeatVerification.VERIFIED
                    } else {
                        ResumeSeatVerification.NONE
                    }
                    val reported = resumeSeatReportedMeta[player.playerId]
                    RoomSeatInfo(
                        seatPlayerId = player.playerId,
                        displayName = meta?.displayName ?: player.name,
                        friendCode = peerSeat?.friendCode ?: player.friendCode ?: meta?.friendCode,
                        isHost = false,
                        isConnected = connected,
                        isReady = connected && verification != ResumeSeatVerification.MATCH_MISMATCH &&
                            verification != ResumeSeatVerification.IDENTITY_CONFLICT,
                        highRollResult = meta?.highRollResult,
                        transportLabel = if (connected) {
                            peerSeat.transportType.label
                        } else {
                            peerSeat?.status?.label ?: "Waiting..."
                        },
                        seatColorIndex = player.seatColorIndex.takeIf { it in 0..3 } ?: (idx % 4),
                        resumeVerification = verification,
                        reportedSaveVersion = reported?.first,
                        reportedSaveTurn = reported?.second,
                        reportedSaveTimestamp = reported?.third
                    )
                }
            }

            val newerGuestSeat = orderedSeats.firstOrNull {
                !it.isHost && it.isConnected && it.resumeVerification == ResumeSeatVerification.GUEST_NEWER
            }
            val mismatchSeat = orderedSeats.firstOrNull {
                !it.isHost && it.isConnected && it.resumeVerification == ResumeSeatVerification.MATCH_MISMATCH
            }
            val warningText = when {
                !resumeConflictMessage.isNullOrBlank() -> resumeConflictMessage
                mismatchSeat != null ->
                    "${mismatchSeat.displayName} has a different saved match ID. Resuming will overwrite their view with Host's Match #${resumedMatch.matchId}."
                newerGuestSeat != null ->
                    "${newerGuestSeat.displayName} has a newer local save (Turn ${newerGuestSeat.reportedSaveTurn ?: resumedMatch.turnNumber} vs Host Turn ${resumedMatch.turnNumber}). Let ${newerGuestSeat.displayName} host to preserve the newer board, or resume with Host's save."
                else -> null
            }

            val updatedRoom = base.copy(
                seats = orderedSeats,
                hostSeatPlayerId = hostSeatId,
                resumedMatchId = resumedMatch.matchId,
                resumedStateVersion = resumedMatch.stateVersion,
                resumedTurnNumber = resumedMatch.turnNumber,
                resumedLastUpdatedTimestamp = resumedMatch.lastUpdatedTimestamp,
                resumeWarningMessage = if (base.phase == RoomPhase.IN_MATCH) null else warningText,
                updatedTimestamp = System.currentTimeMillis()
            )
            _lobbyRoomState.value = updatedRoom
            if (returnToRoomScreen || base.phase != RoomPhase.IN_MATCH) {
                multiplayerManager.broadcastRoomStateSnapshot(
                    roomState = updatedRoom,
                    returnToRoomScreen = returnToRoomScreen
                )
            }
            return
        }

        val hostSummary = _localPublicDeckSummary.value ?: run {
            val pool = buildLocalSessionCardPool(hostSeatId)
            if (pool.isNotEmpty()) {
                val fmt = if (decks.selectedCommanderName.value != null || pool.any { it.zone == GameZone.COMMAND }) {
                    "Commander"
                } else {
                    decks.deckParseResult.value?.detectedFormat?.displayName ?: "Constructed"
                }
                PublicDeckSummary.fromCardPool(
                    deckName = decks.deckNameInput.value.ifBlank { "Host Deck" },
                    formatLabel = fmt,
                    cards = pool
                ).also { _localPublicDeckSummary.value = it }
            } else {
                null
            }
        }

        val hostSeatInfo = RoomSeatInfo(
            seatPlayerId = hostSeatId,
            displayName = friends.localPlayerDisplayName.value.trim().ifEmpty { "Host" },
            friendCode = localFriendCode.value.ifEmpty { null },
            isHost = true,
            isConnected = true,
            isReady = hostSummary != null && hostSummary.totalMainAndCommander > 0,
            highRollResult = hostHighRollResult,
            deckSummary = hostSummary,
            transportLabel = "Host",
            seatColorIndex = 0
        )

        val guestSeatInfos = hostSeats.value.mapIndexed { idx, seat ->
            val meta = guestRoomSeatMeta[seat.seatPlayerId]
            val pendingJoin = board.pendingJoin(seat.seatPlayerId)
            val connected = seat.status == PeerSeatStatus.CONNECTED
            val resolvedSummary = meta?.deckSummary ?: pendingJoin?.deckCards?.takeIf { it.isNotEmpty() }?.let { cards ->
                PublicDeckSummary.fromCardPool(
                    deckName = "${pendingJoin.playerName}'s Deck",
                    formatLabel = if (cards.any { it.zone == GameZone.COMMAND }) "Commander" else "Constructed",
                    cards = cards
                )
            }
            RoomSeatInfo(
                seatPlayerId = seat.seatPlayerId,
                displayName = meta?.displayName
                    ?: pendingJoin?.playerName
                    ?: seat.seatName.substringBefore(" (").ifBlank { "Player ${idx + 2}" },
                friendCode = seat.friendCode ?: meta?.friendCode,
                isHost = false,
                isConnected = connected,
                isReady = connected && (meta?.isReady == true),
                highRollResult = meta?.highRollResult,
                deckSummary = resolvedSummary,
                transportLabel = if (connected) seat.transportType.label else seat.status.label,
                seatColorIndex = (idx + 1) % 4
            )
        }

        val updatedRoom = base.copy(
            seats = listOf(hostSeatInfo) + guestSeatInfos,
            hostSeatPlayerId = hostSeatId,
            resumedMatchId = null,
            resumeWarningMessage = null,
            updatedTimestamp = System.currentTimeMillis()
        )
        _lobbyRoomState.value = updatedRoom
        multiplayerManager.broadcastRoomStateSnapshot(
            roomState = updatedRoom,
            returnToRoomScreen = returnToRoomScreen
        )
    }

    fun observeHostSeats() {
        scope.launch {
            hostSeats.collectLatest { seats ->
                val currentRoom = _lobbyRoomState.value
                if (multiplayerRole.value == MultiplayerRole.HOST && currentRoom != null) {
                    val connectedCount = seats.count { it.status == PeerSeatStatus.CONNECTED }
                    val preserveHostRoom = MatchResumeCoordinator.shouldPreserveHostRoomOnGuestDisconnect(
                        roomPhase = currentRoom.phase,
                        isResumingMatch = _isResumingMultiplayerMatch.value
                    )
                    if (connectedCount > 0) {
                        roomEverHadConnectedGuests = true
                        rebuildAndBroadcastHostRoomState()
                    } else if (!preserveHostRoom &&
                        roomEverHadConnectedGuests &&
                        seats.none {
                            it.status == PeerSeatStatus.GATHERING_ICE ||
                                it.status == PeerSeatStatus.OFFER_READY ||
                                it.status == PeerSeatStatus.CONNECTING
                        }
                    ) {
                        closeLocalRoomAndReturnToLobby()
                    } else {
                        rebuildAndBroadcastHostRoomState()
                    }
                }
            }
        }
    }

    fun guestSeat(seatId: String) = guestRoomSeatMeta[seatId]
    fun guestDeck(seatId: String) = guestRoomDecks[seatId]

    fun resetSeatTracking() {
        board.clearGuestSeats()
        guestRoomDecks.clear()
        guestRoomSeatMeta.clear()
        resumeSeatVerifications.clear()
        resumeSeatReportedMeta.clear()
        resumeConflictMessage = null
        sentResumeHandshakeForRoomId = null
    }

    fun resetRoomHistory() {
        seenRoomMessageIds.clear()
        hostHighRollResult = null
        roomEverHadConnectedGuests = false
    }

    fun disconnect() {
        board.clearGuestSeats()
        guestRoomDecks.clear()
        guestRoomSeatMeta.clear()
        seenRoomMessageIds.clear()
        dismissIncomingRoomMessagePopup()
        hostHighRollResult = null
        _isLocalGuestReady.value = false
        _lobbyRoomState.value = null
        _isResumingMultiplayerMatch.value = false
    }

    fun clearSoloChat() {
        _soloChatMessages.value = emptyList()
    }

    var room: LobbyRoomState?
        get() = _lobbyRoomState.value
        set(value) { _lobbyRoomState.value = value }

    var startingLife: Int
        get() = _lobbyStartingLife.value
        set(value) { _lobbyStartingLife.value = value }

    var resuming: Boolean
        get() = _isResumingMultiplayerMatch.value
        set(value) { _isResumingMultiplayerMatch.value = value }

    fun setReady(ready: Boolean) {
        _isLocalGuestReady.value = ready
    }

    fun enterMatch(state: MatchState, clearWarning: Boolean = true) {
        _lobbyRoomState.update {
            it?.copy(
                phase = RoomPhase.IN_MATCH,
                resumedMatchId = state.matchId,
                resumedStateVersion = state.stateVersion,
                resumedTurnNumber = state.turnNumber,
                resumedLastUpdatedTimestamp = state.lastUpdatedTimestamp,
                resumeWarningMessage = if (clearWarning) null else it.resumeWarningMessage
            )
        }
    }

    suspend fun buildLocalSessionCardPool(ownerId: String) = cardFactory.buildLocalSessionCardPool(
        ownerId = ownerId,
        chosenCommanderName = decks.selectedCommanderName.value?.trim(),
        sessionEntries = decks.sessionSideboardEntries.value,
        parsedDeck = decks.deckParseResult.value,
        rawDeck = decks.deckInput.value
    )

    suspend fun onProfileChanged() {
        when (multiplayerRole.value) {
            MultiplayerRole.HOST -> rebuildAndBroadcastHostRoomState()
            MultiplayerRole.GUEST -> sendLocalGuestDeckAndRoomStatusToHost(updateDeck = false)
            MultiplayerRole.SOLO -> Unit
        }
    }

    fun receiveRoomSnapshot(roomSnapshot: LobbyRoomState, returnToRoomScreen: Boolean, roomClosed: Boolean) {
        scope.launch {
            if (roomClosed) {
                closeLocalRoomAndReturnToLobby()
                return@launch
            }
            val isInitialRoomSnapshot = _lobbyRoomState.value == null && seenRoomMessageIds.isEmpty()
            val mySeatId = localSeatPlayerId.value
            val myName = friends.localPlayerDisplayName.value.trim()
            var newestPeerMessage: RoomChatMessage? = null
            roomSnapshot.chatLog.forEach { msg ->
                val isNew = seenRoomMessageIds.add(msg.id)
                if (isNew) {
                    val isRoomSystemMsg = msg.senderName.equals("Room", ignoreCase = true)
                    val isFromOtherPlayer = if (msg.senderSeatId != null) {
                        msg.senderSeatId != mySeatId
                    } else {
                        myName.isEmpty() || !msg.senderName.equals(myName, ignoreCase = true)
                    }
                    val isRecentIfInitial = !isInitialRoomSnapshot ||
                        (System.currentTimeMillis() - msg.timestamp) <= 8_000L
                    if (!isRoomSystemMsg && isFromOtherPlayer && isRecentIfInitial) {
                        newestPeerMessage = msg
                    }
                }
            }
            if (newestPeerMessage != null) {
                triggerIncomingRoomMessagePopup(newestPeerMessage)
            }
            val resumedId = roomSnapshot.resumedMatchId
            if (!resumedId.isNullOrBlank() && roomSnapshot.phase != RoomPhase.IN_MATCH) {
                _isResumingMultiplayerMatch.value = true
                activeResumeTargetMatchId = resumedId
                _isLocalGuestReady.value = true
            }
            _lobbyRoomState.value = roomSnapshot
            _lobbyStartingLife.value = roomSnapshot.startingLife
            if (!resumedId.isNullOrBlank() &&
                roomSnapshot.phase != RoomPhase.IN_MATCH &&
                sentResumeHandshakeForRoomId != roomSnapshot.roomId
            ) {
                sentResumeHandshakeForRoomId = roomSnapshot.roomId
                sendLocalGuestDeckAndRoomStatusToHost(updateDeck = false)
            }
            if (returnToRoomScreen) {
                _isLocalGuestReady.value = false
                _isResumingMultiplayerMatch.value = false
                activeResumeTargetMatchId = null
                sentResumeHandshakeForRoomId = null
                board.clearGuestPrediction()
                updateLocalTabletopPresence(false)
                destination.value = AppDestination.GAME_ROOM
            } else if (roomSnapshot.phase != RoomPhase.IN_MATCH &&
                destination.value == AppDestination.MULTIPLAYER_LOBBY
            ) {
                destination.value = AppDestination.GAME_ROOM
            }
        }
    }
}
