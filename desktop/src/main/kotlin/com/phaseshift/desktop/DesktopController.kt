package com.phaseshift.desktop

import com.phaseshift.app.data.network.LobbyRoomState
import com.phaseshift.app.data.network.LocalSeatResolution
import com.phaseshift.app.data.network.MatchResumeCoordinator
import com.phaseshift.app.data.network.NetworkEnvelope
import com.phaseshift.app.data.network.PublicDeckSummary
import com.phaseshift.app.data.network.RoomChatMessage
import com.phaseshift.app.data.network.RoomPhase
import com.phaseshift.app.data.network.RoomSeatInfo
import com.phaseshift.app.data.network.StartingPlayerRule
import com.phaseshift.app.data.persistence.FriendRelationStatus
import com.phaseshift.app.data.persistence.FriendsRepository
import com.phaseshift.app.data.persistence.LocalFriendProfile
import com.phaseshift.app.data.persistence.MatchPersistenceRepository
import com.phaseshift.app.data.persistence.MatchSummary
import com.phaseshift.app.data.persistence.SavedDeck
import com.phaseshift.app.data.persistence.SavedFriend
import com.phaseshift.app.game.model.CardInstance
import com.phaseshift.app.game.model.GameAction
import com.phaseshift.app.game.model.GameReducer
import com.phaseshift.app.game.model.GameZone
import com.phaseshift.app.game.model.MatchState
import com.phaseshift.app.game.model.PlayerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

enum class DesktopScreenTab {
    PLAY,
    MULTIPLAYER,
    DECKS,
    TABLETOP
}

class DesktopController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val dataDir: File = File(System.getProperty("user.home"), ".phaseshift").apply { mkdirs() }

    private val friendsRepo = FriendsRepository(dataDir)
    private val persistenceRepo = MatchPersistenceRepository(dataDir)
    val deckResolver = DesktopDeckResolver(dataDir)

    private val _activeTab = MutableStateFlow(DesktopScreenTab.PLAY)
    val activeTab: StateFlow<DesktopScreenTab> = _activeTab.asStateFlow()

    private val _profile = MutableStateFlow(LocalFriendProfile(friendCode = "", displayName = "Desktop Player"))
    val profile: StateFlow<LocalFriendProfile> = _profile.asStateFlow()

    private val _savedFriends = MutableStateFlow<List<SavedFriend>>(emptyList())
    val savedFriends: StateFlow<List<SavedFriend>> = _savedFriends.asStateFlow()

    private val _savedDecks = MutableStateFlow<List<SavedDeck>>(emptyList())
    val savedDecks: StateFlow<List<SavedDeck>> = _savedDecks.asStateFlow()

    private val _activeDeckId = MutableStateFlow<String?>(null)
    val activeDeckId: StateFlow<String?> = _activeDeckId.asStateFlow()

    private val _savedMatches = MutableStateFlow<List<MatchSummary>>(emptyList())
    val savedMatches: StateFlow<List<MatchSummary>> = _savedMatches.asStateFlow()

    private val _activeMatch = MutableStateFlow<MatchState?>(null)
    val activeMatch: StateFlow<MatchState?> = _activeMatch.asStateFlow()

    private val _lobbyRoomState = MutableStateFlow<LobbyRoomState?>(null)
    val lobbyRoomState: StateFlow<LobbyRoomState?> = _lobbyRoomState.asStateFlow()

    private val _soloChatMessages = MutableStateFlow<List<RoomChatMessage>>(emptyList())
    val matchChatMessages: StateFlow<List<RoomChatMessage>> = combine(
        _lobbyRoomState,
        _soloChatMessages
    ) { room, solo -> room?.chatLog ?: solo }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _matchElapsedSeconds = MutableStateFlow(0L)
    val matchElapsedSeconds: StateFlow<Long> = _matchElapsedSeconds.asStateFlow()

    private val _isLocalGuestReady = MutableStateFlow(false)
    val isLocalGuestReady: StateFlow<Boolean> = _isLocalGuestReady.asStateFlow()

    private val undoStack = ArrayDeque<MatchState>()
    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val guestDecksBySeat = ConcurrentHashMap<String, List<CardInstance>>()
    private val guestMetaBySeat = ConcurrentHashMap<String, RoomSeatInfo>()
    private var matchClockJob: Job? = null

    val network: DesktopNetworkTransport = DesktopNetworkTransport(
        onFriendDiscovered = { code, name, lanIp ->
            scope.launch {
                val updated = friendsRepo.updateExistingFriendProfile(code, name, lanIp)
                _savedFriends.value = updated
            }
        },
        onFriendRequestReceived = { code, name, lanIp ->
            scope.launch {
                val (updated, autoAccepted) = friendsRepo.receiveIncomingFriendRequest(code, name, lanIp)
                _savedFriends.value = updated
                if (autoAccepted) {
                    network.sendFriendAccept(code)
                    postBanner("$name ($code) is now confirmed as a friend!")
                } else {
                    postBanner("Friend request received from $name ($code)")
                }
            }
        },
        onFriendRequestAccepted = { code, name, lanIp ->
            scope.launch {
                _savedFriends.value = friendsRepo.confirmFriend(code, name, lanIp)
                postBanner("$name ($code) accepted your friend request!")
            }
        },
        onFriendRequestDenied = { code ->
            scope.launch {
                _savedFriends.value = friendsRepo.removeFriend(code)
            }
        },
        onHostPeerConnected = { seatId ->
            scope.launch {
                rebuildAndBroadcastHostRoomState()
                val match = _activeMatch.value
                if (match != null && _lobbyRoomState.value?.phase == RoomPhase.IN_MATCH) {
                    network.broadcastStateSnapshot(match, undoDepth = undoStack.size)
                }
                postBanner("Peer connected in $seatId")
            }
        },
        onHostReceivedActionRequest = { senderId, action, clientActionId ->
            scope.launch {
                handleHostReceivedGuestAction(senderId, action, clientActionId)
            }
        },
        onHostReceivedUndoRequest = { senderId ->
            scope.launch {
                handleHostUndoRequest(senderId)
            }
        },
        onHostReceivedGuestRoomUpdate = { seatId, friendCode, update ->
            scope.launch {
                handleHostReceivedGuestRoomUpdate(seatId, friendCode, update)
            }
        },
        onGuestConnectedToHost = { assignedSeat ->
            scope.launch {
                _activeTab.value = DesktopScreenTab.MULTIPLAYER
                postBanner("Connected to Host as $assignedSeat")
                sendLocalGuestRoomUpdate(includeDeck = true)
            }
        },
        onGuestReceivedStateSnapshot = { state, undoDepth, _ ->
            scope.launch {
                _activeMatch.value = state
                _canUndo.value = undoDepth > 0
                if (state.elapsedMatchSeconds > _matchElapsedSeconds.value) {
                    _matchElapsedSeconds.value = state.elapsedMatchSeconds
                    network.updateLocalMatchElapsedSeconds(state.elapsedMatchSeconds)
                }
                if (_activeTab.value != DesktopScreenTab.TABLETOP) {
                    _activeTab.value = DesktopScreenTab.TABLETOP
                }
                ensureMatchClockRunning()
                persistenceRepo.saveMatch(state)
                refreshSavedMatches()
            }
        },
        onGuestReceivedAppliedAction = { applied ->
            scope.launch {
                val base = _activeMatch.value ?: return@launch
                if (base.matchId != applied.matchId) return@launch
                val resolvedElapsed = maxOf(_matchElapsedSeconds.value, applied.elapsedMatchSeconds)
                _matchElapsedSeconds.value = resolvedElapsed
                network.updateLocalMatchElapsedSeconds(resolvedElapsed)
                val next = GameReducer.reduce(
                    base.copy(elapsedMatchSeconds = resolvedElapsed),
                    applied.action
                )
                _activeMatch.value = next
                _canUndo.value = applied.undoDepth > 0
            }
        },
        onGuestReceivedRoomSnapshot = { roomState, returnToRoom, roomClosed ->
            scope.launch {
                if (roomClosed) {
                    _lobbyRoomState.value = null
                    network.disconnectAndResetToSolo()
                    _activeTab.value = DesktopScreenTab.MULTIPLAYER
                    postBanner("Host closed the room.")
                    return@launch
                }
                _lobbyRoomState.value = roomState
                if (returnToRoom) {
                    _activeTab.value = DesktopScreenTab.MULTIPLAYER
                }
            }
        },
        onPeerElapsedTimeSynced = { elapsed ->
            if (elapsed > _matchElapsedSeconds.value) {
                _matchElapsedSeconds.value = elapsed
                network.updateLocalMatchElapsedSeconds(elapsed)
            }
        }
    )

    init {
        scope.launch {
            val loadedProfile = friendsRepo.getOrCreateLocalProfile(defaultName = "Desktop Player")
            _profile.value = loadedProfile
            _savedFriends.value = friendsRepo.listFriends()
            network.startPresence(loadedProfile.friendCode, loadedProfile.displayName)
            network.scanFriendsOnline(_savedFriends.value.map { it.friendCode })

            val decks = persistenceRepo.listSavedDecks()
            if (decks.isEmpty()) {
                val starter = SavedDeck(
                    deckId = "starter_atraxa_desktop",
                    name = "Atraxa Counters (Starter)",
                    formatLabel = "Commander",
                    commanderName = "Atraxa, Praetors' Voice",
                    cardCount = 46,
                    rawContent = DesktopDeckResolver.STARTER_COMMANDER_DECK
                )
                persistenceRepo.saveDeck(starter)
                _savedDecks.value = listOf(starter)
                _activeDeckId.value = starter.deckId
            } else {
                _savedDecks.value = decks
                _activeDeckId.value = decks.first().deckId
            }
            refreshSavedMatches()
        }
    }

    fun selectTab(tab: DesktopScreenTab) {
        _activeTab.value = tab
    }

    fun postBanner(message: String?) {
        _statusBanner.value = message
    }

    fun updateDisplayName(newName: String) {
        val clean = newName.trim().take(28)
        if (clean.isEmpty()) return
        scope.launch {
            val updated = _profile.value.copy(displayName = clean)
            friendsRepo.saveLocalProfile(updated)
            _profile.value = updated
            network.startPresence(updated.friendCode, updated.displayName)
            if (network.role.value == DesktopRole.HOST) {
                rebuildAndBroadcastHostRoomState()
            }
        }
    }

    fun addFriendByCode(rawCode: String) {
        val clean = FriendsRepository.normalizeFriendCode(rawCode)
        if (clean.length < 4 || clean == _profile.value.friendCode) return
        scope.launch {
            _savedFriends.value = friendsRepo.addOrUpdateFriend(
                friendCode = clean,
                displayName = "Friend $clean",
                status = FriendRelationStatus.SENT
            )
            network.sendFriendRequest(clean)
            postBanner("Sent friend request to $clean")
        }
    }

    fun confirmFriendRequest(code: String) {
        scope.launch {
            val friend = _savedFriends.value.firstOrNull { it.friendCode.equals(code, ignoreCase = true) }
            _savedFriends.value = friendsRepo.confirmFriend(code, friend?.displayName)
            network.sendFriendAccept(code)
            network.scanFriendsOnline(listOf(code))
        }
    }

    fun removeOrDenyFriend(code: String) {
        scope.launch {
            network.sendFriendDeny(code)
            _savedFriends.value = friendsRepo.removeFriend(code)
        }
    }

    fun scanFriendsOnline() {
        network.scanFriendsOnline(_savedFriends.value.map { it.friendCode })
        postBanner("Scanning LAN & Internet for online friends...")
    }

    fun selectActiveDeck(deckId: String) {
        _activeDeckId.value = deckId
        if (network.role.value == DesktopRole.HOST) {
            scope.launch { rebuildAndBroadcastHostRoomState() }
        } else if (network.role.value == DesktopRole.GUEST) {
            scope.launch { sendLocalGuestRoomUpdate(includeDeck = true) }
        }
    }

    fun saveDeck(name: String, rawText: String, formatLabel: String = "Commander") {
        val cleanName = name.trim().ifEmpty { "Untitled Deck" }
        val entries = deckResolver.parseDeckEntries(rawText)
        val count = entries.sumOf { it.quantity }
        val cmdr = entries.firstOrNull { it.zone == com.phaseshift.app.domain.deck.DeckZone.COMMANDER }?.cardName
        scope.launch {
            val deck = SavedDeck(
                deckId = UUID.randomUUID().toString().take(12),
                name = cleanName,
                formatLabel = formatLabel,
                commanderName = cmdr,
                cardCount = count,
                rawContent = rawText.trim()
            )
            persistenceRepo.saveDeck(deck)
            _savedDecks.value = persistenceRepo.listSavedDecks()
            _activeDeckId.value = deck.deckId
            postBanner("Saved deck \"$cleanName\" ($count cards)")
        }
    }

    fun deleteDeck(deckId: String) {
        scope.launch {
            persistenceRepo.deleteDeck(deckId)
            val remaining = persistenceRepo.listSavedDecks()
            _savedDecks.value = remaining
            if (_activeDeckId.value == deckId) {
                _activeDeckId.value = remaining.firstOrNull()?.deckId
            }
        }
    }

    fun activeDeck(): SavedDeck? =
        _savedDecks.value.firstOrNull { it.deckId == _activeDeckId.value } ?: _savedDecks.value.firstOrNull()

    fun openHostRoom() {
        val roomId = network.prepareHostRoom("player_1")
        if (_lobbyRoomState.value == null) {
            _lobbyRoomState.value = LobbyRoomState(
                roomId = roomId,
                phase = RoomPhase.PRE_MATCH,
                startingLife = 40,
                hostSeatPlayerId = "player_1"
            )
        }
        scope.launch { rebuildAndBroadcastHostRoomState() }
        _activeTab.value = DesktopScreenTab.MULTIPLAYER
    }

    fun updateRoomRules(transform: (LobbyRoomState) -> LobbyRoomState) {
        if (network.role.value != DesktopRole.HOST) return
        _lobbyRoomState.update { cur ->
            val base = cur ?: LobbyRoomState(roomId = network.prepareHostRoom("player_1"))
            transform(base).copy(updatedTimestamp = System.currentTimeMillis())
        }
        scope.launch { rebuildAndBroadcastHostRoomState() }
    }

    fun toggleGuestReady() {
        if (network.role.value != DesktopRole.GUEST) return
        _isLocalGuestReady.value = !_isLocalGuestReady.value
        scope.launch { sendLocalGuestRoomUpdate(includeDeck = false) }
    }

    fun startSoloMatch(startingLife: Int = 40, playerCount: Int = 2) {
        val deck = activeDeck() ?: return
        scope.launch {
            _isBusy.value = true
            network.disconnectAndResetToSolo()
            _soloChatMessages.value = emptyList()
            undoStack.clear()
            _canUndo.value = false
            _matchElapsedSeconds.value = 0L
            network.updateLocalMatchElapsedSeconds(0L)

            val clampedPlayers = playerCount.coerceIn(2, 4)
            val players = buildList {
                add(
                    PlayerState(
                        playerId = "player_1",
                        name = _profile.value.displayName,
                        life = startingLife,
                        friendCode = _profile.value.friendCode,
                        seatColorIndex = 0
                    )
                )
                for (i in 1 until clampedPlayers) {
                    add(
                        PlayerState(
                            playerId = "opponent_$i",
                            name = "Goldfish Seat ${i + 1}",
                            life = startingLife,
                            seatColorIndex = i
                        )
                    )
                }
            }

            val allCards = mutableListOf<CardInstance>()
            players.forEach { seat ->
                allCards.addAll(deckResolver.buildCardInstancesForDeck(deck.rawContent, seat.playerId))
            }

            val matchId = UUID.randomUUID().toString().take(8)
            val initial = GameReducer.reduce(
                MatchState(
                    matchId = matchId,
                    players = emptyList(),
                    activePlayerId = "",
                    cards = emptyList(),
                    hostPlayerId = "player_1"
                ),
                GameAction.StartMatch(
                    matchId = matchId,
                    players = players,
                    initialCards = allCards,
                    startingHandSize = 7,
                    isMultiplayerMatch = false
                )
            ).copy(hostPlayerId = "player_1")
            _activeMatch.value = initial
            persistenceRepo.saveMatch(initial)
            refreshSavedMatches()
            _isBusy.value = false
            _activeTab.value = DesktopScreenTab.TABLETOP
            ensureMatchClockRunning()
        }
    }

    fun startHostMultiplayerMatch() {
        if (network.role.value != DesktopRole.HOST) return
        val deck = activeDeck() ?: return
        val room = _lobbyRoomState.value ?: return
        scope.launch {
            _isBusy.value = true
            undoStack.clear()
            _canUndo.value = false
            _matchElapsedSeconds.value = 0L
            network.updateLocalMatchElapsedSeconds(0L)

            val hostId = network.localSeatPlayerId.value
            val connectedSeats = network.hostSeats.value.filter { it.status == DesktopSeatStatus.CONNECTED }
            val players = buildList {
                add(
                    PlayerState(
                        playerId = hostId,
                        name = _profile.value.displayName,
                        life = room.startingLife,
                        friendCode = _profile.value.friendCode,
                        seatColorIndex = 0
                    )
                )
                connectedSeats.forEachIndexed { idx, seat ->
                    val meta = guestMetaBySeat[seat.seatPlayerId]
                    add(
                        PlayerState(
                            playerId = seat.seatPlayerId,
                            name = meta?.displayName ?: seat.seatName,
                            life = room.startingLife,
                            friendCode = seat.friendCode.orEmpty(),
                            seatColorIndex = idx + 1
                        )
                    )
                }
            }

            val cards = mutableListOf<CardInstance>()
            cards.addAll(deckResolver.buildCardInstancesForDeck(deck.rawContent, hostId))
            connectedSeats.forEach { seat ->
                val guestCards = guestDecksBySeat[seat.seatPlayerId]
                if (!guestCards.isNullOrEmpty()) {
                    cards.addAll(guestCards.map { it.copy(ownerId = seat.seatPlayerId, controllerId = seat.seatPlayerId) })
                } else {
                    cards.addAll(deckResolver.buildCardInstancesForDeck(deck.rawContent, seat.seatPlayerId))
                }
            }

            val startingSeatId = when (room.startingPlayerRule) {
                StartingPlayerRule.HOST -> hostId
                StartingPlayerRule.SEAT -> room.designatedFirstPlayerId ?: hostId
                StartingPlayerRule.LAST_LOSER -> room.lastLoserSeatId ?: players.random().playerId
                StartingPlayerRule.RANDOM -> players.random().playerId
            }

            val matchId = UUID.randomUUID().toString().take(8)
            val started = GameReducer.reduce(
                MatchState(
                    matchId = matchId,
                    players = emptyList(),
                    activePlayerId = "",
                    cards = emptyList(),
                    hostPlayerId = hostId
                ),
                GameAction.StartMatch(
                    matchId = matchId,
                    players = players,
                    initialCards = cards,
                    startingHandSize = room.startingHandSize,
                    isMultiplayerMatch = true,
                    startingPlayerId = startingSeatId,
                    allowUndo = room.allowUndo,
                    allowUndoDuringOtherTurns = room.allowUndoDuringOtherTurns
                )
            ).copy(hostPlayerId = hostId)
            _activeMatch.value = started
            _lobbyRoomState.update { it?.copy(phase = RoomPhase.IN_MATCH) }
            rebuildAndBroadcastHostRoomState()
            network.broadcastStateSnapshot(started, undoDepth = 0, clearPendingActions = true)
            persistenceRepo.saveMatch(started)
            refreshSavedMatches()
            _isBusy.value = false
            _activeTab.value = DesktopScreenTab.TABLETOP
            ensureMatchClockRunning()
        }
    }

    fun resumeSavedMatch(matchId: String) {
        scope.launch {
            val loaded = persistenceRepo.loadMatch(matchId) ?: return@launch
            undoStack.clear()
            _canUndo.value = false
            _matchElapsedSeconds.value = loaded.elapsedMatchSeconds
            network.updateLocalMatchElapsedSeconds(loaded.elapsedMatchSeconds)
            if (loaded.isMultiplayerMatch) {
                val seatResolution = MatchResumeCoordinator.resolveLocalSeatForSavedMatch(
                    matchState = loaded,
                    localFriendCode = _profile.value.friendCode,
                    localDisplayName = _profile.value.displayName
                )
                val hostSeatId = when (seatResolution) {
                    is LocalSeatResolution.Resolved -> seatResolution.seat.playerId
                    is LocalSeatResolution.Ambiguous -> loaded.effectiveHostPlayerId()
                        ?: loaded.players.firstOrNull()?.playerId
                        ?: "player_1"
                }
                val plan = MatchResumeCoordinator.buildResumedHostSeatPlan(
                    matchState = loaded,
                    hostSeatPlayerId = hostSeatId,
                    localFriendCode = _profile.value.friendCode,
                    localDisplayName = _profile.value.displayName
                )
                val updated = plan?.updatedMatchState ?: loaded
                val roomId = network.prepareHostRoom(hostSeatId)
                _activeMatch.value = updated
                _lobbyRoomState.value = LobbyRoomState(
                    roomId = roomId,
                    phase = RoomPhase.IN_MATCH,
                    hostSeatPlayerId = hostSeatId,
                    resumedMatchId = updated.matchId,
                    resumedStateVersion = updated.stateVersion,
                    resumedTurnNumber = updated.turnNumber
                )
                network.broadcastStateSnapshot(updated, undoDepth = 0, clearPendingActions = true)
                postBanner("Resumed multiplayer match #${updated.matchId} as Host ($hostSeatId)")
            } else {
                network.disconnectAndResetToSolo()
                _activeMatch.value = loaded
            }
            _activeTab.value = DesktopScreenTab.TABLETOP
            ensureMatchClockRunning()
        }
    }

    fun deleteSavedMatch(matchId: String) {
        scope.launch {
            persistenceRepo.deleteMatch(matchId)
            refreshSavedMatches()
        }
    }

    fun dispatchAction(action: GameAction) {
        val current = _activeMatch.value ?: return
        val localSeat = network.localSeatPlayerId.value
        when (network.role.value) {
            DesktopRole.SOLO -> {
                undoStack.addLast(current)
                while (undoStack.size > 80) undoStack.removeFirst()
                _canUndo.value = undoStack.isNotEmpty()
                val next = GameReducer.reduce(
                    current.copy(elapsedMatchSeconds = _matchElapsedSeconds.value),
                    action
                )
                _activeMatch.value = next
                scope.launch {
                    persistenceRepo.saveMatch(next)
                    refreshSavedMatches()
                }
            }
            DesktopRole.HOST -> {
                if (!GameReducer.isActionAuthorized(current, localSeat, action, isMultiplayer = true)) return
                undoStack.addLast(current)
                while (undoStack.size > 80) undoStack.removeFirst()
                _canUndo.value = undoStack.isNotEmpty()
                val next = GameReducer.reduce(
                    current.copy(elapsedMatchSeconds = _matchElapsedSeconds.value),
                    action
                )
                _activeMatch.value = next
                network.broadcastAppliedAction(
                    matchId = next.matchId,
                    actorPlayerId = localSeat,
                    action = action,
                    undoDepth = undoStack.size
                )
                scope.launch {
                    persistenceRepo.saveMatch(next)
                    refreshSavedMatches()
                }
            }
            DesktopRole.GUEST -> {
                if (!GameReducer.isActionAuthorized(current, localSeat, action, isMultiplayer = true)) return
                val clientActionId = UUID.randomUUID().toString()
                network.sendActionRequestToHost(action, clientActionId)
            }
        }
    }

    fun undoLastAction() {
        val current = _activeMatch.value ?: return
        val isMp = network.role.value != DesktopRole.SOLO || current.isMultiplayerMatch
        if (!current.canPlayerUndo(network.localSeatPlayerId.value, isMp)) return
        when (network.role.value) {
            DesktopRole.GUEST -> network.sendUndoRequestToHost()
            DesktopRole.SOLO, DesktopRole.HOST -> handleHostUndoRequest(network.localSeatPlayerId.value)
        }
    }

    fun sendChatMessage(rawText: String) {
        val trimmed = rawText.trim().take(180)
        if (trimmed.isEmpty()) return
        val sender = _profile.value.displayName
        val localSeat = network.localSeatPlayerId.value
        val elapsed = if (_activeTab.value == DesktopScreenTab.TABLETOP) _matchElapsedSeconds.value else null
        when (network.role.value) {
            DesktopRole.SOLO -> {
                val msg = RoomChatMessage(
                    id = UUID.randomUUID().toString(),
                    senderName = sender,
                    text = trimmed,
                    senderSeatId = localSeat,
                    matchElapsedSeconds = elapsed
                )
                _soloChatMessages.update { (it + msg).takeLast(60) }
            }
            DesktopRole.HOST -> {
                appendHostChatMessage(sender, trimmed, isSystem = false, seatId = localSeat, elapsed = elapsed)
                scope.launch { rebuildAndBroadcastHostRoomState() }
            }
            DesktopRole.GUEST -> {
                scope.launch { sendLocalGuestRoomUpdate(includeDeck = false, chatMessage = trimmed) }
            }
        }
    }

    private fun handleHostReceivedGuestAction(senderId: String, action: GameAction, clientActionId: String?) {
        val current = _activeMatch.value ?: return
        if (!GameReducer.isActionAuthorized(current, senderId, action, isMultiplayer = true)) return
        undoStack.addLast(current)
        while (undoStack.size > 80) undoStack.removeFirst()
        _canUndo.value = undoStack.isNotEmpty()
        val next = GameReducer.reduce(
            current.copy(elapsedMatchSeconds = _matchElapsedSeconds.value),
            action
        )
        _activeMatch.value = next
        network.broadcastAppliedAction(
            matchId = next.matchId,
            actorPlayerId = senderId,
            action = action,
            clientActionId = clientActionId,
            undoDepth = undoStack.size
        )
    }

    private fun handleHostUndoRequest(requesterSeatId: String) {
        val current = _activeMatch.value ?: return
        val isMp = network.role.value != DesktopRole.SOLO || current.isMultiplayerMatch
        if (!current.canPlayerUndo(requesterSeatId, isMp)) return
        val previous = undoStack.removeLastOrNull() ?: return
        _canUndo.value = undoStack.isNotEmpty()
        val restored = previous.copy(elapsedMatchSeconds = _matchElapsedSeconds.value)
        _activeMatch.value = restored
        if (network.role.value == DesktopRole.HOST) {
            network.broadcastStateSnapshot(restored, undoDepth = undoStack.size, clearPendingActions = true)
        }
    }

    private suspend fun handleHostReceivedGuestRoomUpdate(
        seatId: String,
        friendCode: String?,
        update: NetworkEnvelope.GuestRoomUpdate
    ) {
        if (update.updateDeck || update.deckCards.isNotEmpty()) {
            guestDecksBySeat[seatId] = update.deckCards
        }
        guestMetaBySeat[seatId] = RoomSeatInfo(
            seatPlayerId = seatId,
            displayName = update.displayName,
            friendCode = friendCode.orEmpty(),
            isHost = false,
            isConnected = true,
            isReady = update.isReady,
            deckSummary = update.deckSummary
        )
        val chatText = update.chatMessage
        if (!chatText.isNullOrBlank()) {
            val elapsed = if (_lobbyRoomState.value?.phase == RoomPhase.IN_MATCH) _matchElapsedSeconds.value else null
            appendHostChatMessage(update.displayName, chatText.take(180), isSystem = false, seatId = seatId, elapsed = elapsed)
        }
        rebuildAndBroadcastHostRoomState()
    }

    private suspend fun sendLocalGuestRoomUpdate(includeDeck: Boolean, chatMessage: String? = null) {
        val deck = activeDeck()
        val seatId = network.localSeatPlayerId.value
        val cards = if (includeDeck && deck != null) {
            deckResolver.buildCardInstancesForDeck(deck.rawContent, seatId)
        } else null
        val summary = if (cards != null && deck != null) {
            PublicDeckSummary.fromCardPool(deck.name, deck.formatLabel, cards)
        } else null
        network.sendGuestRoomUpdateToHost(
            NetworkEnvelope.GuestRoomUpdate(
                senderPlayerId = seatId,
                displayName = _profile.value.displayName,
                isReady = _isLocalGuestReady.value,
                deckSummary = summary,
                deckCards = cards.orEmpty(),
                updateDeck = cards != null,
                chatMessage = chatMessage,
                senderFriendCode = _profile.value.friendCode
            )
        )
    }

    private fun appendHostChatMessage(
        senderName: String,
        text: String,
        isSystem: Boolean,
        seatId: String?,
        elapsed: Long?
    ) {
        val entry = RoomChatMessage(
            id = UUID.randomUUID().toString(),
            senderName = senderName,
            text = text,
            isSystemEvent = isSystem,
            senderSeatId = seatId,
            matchElapsedSeconds = elapsed
        )
        _lobbyRoomState.update { cur ->
            val base = cur ?: LobbyRoomState(roomId = network.prepareHostRoom())
            base.copy(chatLog = (base.chatLog + entry).takeLast(50))
        }
    }

    private suspend fun rebuildAndBroadcastHostRoomState() {
        if (network.role.value != DesktopRole.HOST) return
        val deck = activeDeck()
        val hostSeatId = network.localSeatPlayerId.value
        val hostSummary = deck?.let {
            PublicDeckSummary(
                deckName = it.name,
                formatLabel = it.formatLabel,
                mainboardCount = it.cardCount,
                commanderNames = listOfNotNull(it.commanderName)
            )
        }
        val seats = buildList {
            add(
                RoomSeatInfo(
                    seatPlayerId = hostSeatId,
                    displayName = _profile.value.displayName,
                    friendCode = _profile.value.friendCode,
                    isHost = true,
                    isConnected = true,
                    isReady = true,
                    deckSummary = hostSummary,
                    seatColorIndex = 0
                )
            )
            network.hostSeats.value.forEachIndexed { idx, seat ->
                val meta = guestMetaBySeat[seat.seatPlayerId]
                add(
                    RoomSeatInfo(
                        seatPlayerId = seat.seatPlayerId,
                        displayName = meta?.displayName ?: seat.seatName,
                        friendCode = seat.friendCode.orEmpty(),
                        isHost = false,
                        isConnected = seat.status == DesktopSeatStatus.CONNECTED,
                        isReady = meta?.isReady ?: false,
                        transportLabel = seat.transportLabel.ifBlank { null },
                        deckSummary = meta?.deckSummary,
                        seatColorIndex = idx + 1
                    )
                )
            }
        }
        val updated = (_lobbyRoomState.value ?: LobbyRoomState(roomId = network.prepareHostRoom(hostSeatId)))
            .copy(
                seats = seats,
                hostSeatPlayerId = hostSeatId,
                updatedTimestamp = System.currentTimeMillis()
            )
        _lobbyRoomState.value = updated
        network.broadcastRoomStateSnapshot(updated)
    }

    private fun ensureMatchClockRunning() {
        if (matchClockJob != null) return
        matchClockJob = scope.launch {
            while (isActive) {
                delay(1_000L)
                if (_activeTab.value == DesktopScreenTab.TABLETOP && _activeMatch.value != null) {
                    val next = _matchElapsedSeconds.value + 1L
                    _matchElapsedSeconds.value = next
                    network.updateLocalMatchElapsedSeconds(next)
                    if (network.role.value == DesktopRole.GUEST && next % 3L == 0L) {
                        network.sendPresenceHeartbeatToHost(isOnTabletop = true)
                    }
                }
            }
        }
    }

    private suspend fun refreshSavedMatches() {
        _savedMatches.value = persistenceRepo.listSavedMatches()
    }

    fun shutdown() {
        matchClockJob?.cancel()
        network.shutdown()
    }
}
