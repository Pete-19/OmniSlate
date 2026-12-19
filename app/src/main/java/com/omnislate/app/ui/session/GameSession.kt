package com.omnislate.app.ui.session

import android.app.Application
import com.omnislate.app.data.network.FriendOnlineStatus
import com.omnislate.app.data.network.IncomingGuestSeatResolution
import com.omnislate.app.data.network.IncomingMatchInvite
import com.omnislate.app.data.network.LobbyRoomState
import com.omnislate.app.data.network.LocalSeatResolution
import com.omnislate.app.data.network.MatchResumeCoordinator
import com.omnislate.app.data.network.MultiplayerRole
import com.omnislate.app.data.network.NetworkEnvelope
import com.omnislate.app.data.network.PeerSeatState
import com.omnislate.app.data.network.PeerSeatStatus
import com.omnislate.app.data.network.RoomPhase
import com.omnislate.app.data.network.SmartResumeLocalAction
import com.omnislate.app.data.network.StartingPlayerRule
import com.omnislate.app.data.network.WebRtcMultiplayerManager
import com.omnislate.app.data.persistence.FriendRelationStatus
import com.omnislate.app.data.persistence.FriendsRepository
import com.omnislate.app.data.persistence.MatchPersistenceRepository
import com.omnislate.app.data.persistence.SavedDeck
import com.omnislate.app.data.persistence.SavedFriend
import com.omnislate.app.domain.deck.DeckParser
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameAction
import com.omnislate.app.game.model.GameReducer
import com.omnislate.app.game.model.MatchState
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.ui.AppDestination
import com.omnislate.app.ui.AppLoadingKind
import com.omnislate.app.ui.LoadingController
import com.omnislate.app.ui.MainViewModel.Companion.GOLDFISH_MATCH_ID
import com.omnislate.app.ui.MainViewModel.Companion.LOCAL_PLAYER_ID
import com.omnislate.app.ui.SettingsStore
import com.omnislate.app.ui.deck.DeckLibrary
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Coordinates navigation, invites, resume and match launch for one activity-scoped session. */
internal class GameSession(
    application: Application,
    private val scope: CoroutineScope,
    private val persistenceRepository: MatchPersistenceRepository,
    friendsRepository: FriendsRepository,
    private val settings: SettingsStore,
    private val decks: DeckLibrary,
    private val deckParser: DeckParser,
    private val cardFactory: MatchCardFactory,
    private val loading: LoadingController
) {
    private val _pendingResumeSeatSelectionMatch = MutableStateFlow<MatchState?>(null)
    val pendingResumeSeatSelectionMatch: StateFlow<MatchState?> = _pendingResumeSeatSelectionMatch.asStateFlow()

    private var returnToRoomFromDeckBuilder: Boolean = false

    private val _currentDestination = MutableStateFlow(AppDestination.HOME)
    val currentDestination: StateFlow<AppDestination> = _currentDestination.asStateFlow()

    private var guestSyncLoadingToken: Long? = null

    private var matchLaunchJob: Job? = null

    private val _oracleInitialTab = MutableStateFlow(0)
    val oracleInitialTab: StateFlow<Int> = _oracleInitialTab.asStateFlow()

    private val multiplayerManager = createMultiplayerManager(application)
    val board: MatchController = MatchController(
        scope, persistenceRepository, multiplayerManager,
        isInMatchRoom = ::isInMatchRoom,
        isTabletopActive = { _currentDestination.value == AppDestination.TABLETOP }
    )
    val friends: FriendController = FriendController(scope, friendsRepository, multiplayerManager, ::onProfileChanged)
    val lobby: LobbyController = LobbyController(
        scope, persistenceRepository, multiplayerManager, board, friends, decks, cardFactory,
        settings.appSettings.value.defaultStartingLife, _currentDestination,
        ::closeLocalRoomAndReturnToLobby, ::updateLocalTabletopPresence
    )

    fun shutdown() = multiplayerManager.shutdown()

    private fun isInMatchRoom(): Boolean = lobby.room?.phase == RoomPhase.IN_MATCH

    private suspend fun onProfileChanged(): Unit = lobby.onProfileChanged()

    val localFriendCode: StateFlow<String> = multiplayerManager.localFriendCode
    val onlineFriends: StateFlow<Map<String, FriendOnlineStatus>> = multiplayerManager.onlineFriends
    val incomingInvite: StateFlow<IncomingMatchInvite?> = multiplayerManager.incomingInvite
    val waitingToJoinResumedMatchId: StateFlow<String?> = multiplayerManager.waitingToJoinResumedMatchId

    val multiplayerRole: StateFlow<MultiplayerRole> = multiplayerManager.role
    val localSeatPlayerId: StateFlow<String> = multiplayerManager.localSeatPlayerId
    val hostSeats: StateFlow<List<PeerSeatState>> = multiplayerManager.hostSeats
    val guestStatus: StateFlow<PeerSeatStatus> = multiplayerManager.guestStatus
    val guestAnswerCode: StateFlow<String?> = multiplayerManager.guestAnswerCode
    val guestError: StateFlow<String?> = multiplayerManager.guestError
    val multiplayerTransportLabel: StateFlow<String> = multiplayerManager.transportLabel
    val presentTabletopPlayerIds: StateFlow<Set<String>> = multiplayerManager.presentTabletopPlayerIds

    private fun createMultiplayerManager(application: Application): WebRtcMultiplayerManager = WebRtcMultiplayerManager(
        context = application,
        onFriendDiscoveredOrUpdated = { code, name, ip -> friends.onFriendDiscoveredOrUpdated(code, name, ip) },
        onFriendRequestReceived = { code, name, ip -> friends.onFriendRequestReceived(code, name, ip) },
        onFriendRequestAccepted = { code, name, ip -> friends.onFriendRequestAccepted(code, name, ip) },
        onFriendRequestDenied = { code -> friends.onFriendRequestDenied(code) },
        onHostReceivedActionRequest = { sender, action, id -> board.handleIncomingGuestActionOnHost(sender, action, id) },
        onHostReceivedUndoRequest = { sender -> scope.launch { board.performHostUndo(sender) } },
        onHostReceivedGuestRoomUpdate = { sender, code, update ->
            lobby.handleIncomingGuestRoomUpdateOnHost(sender, code, update)
        },
        onHostPeerConnected = ::onHostPeerConnected,
        onGuestReceivedStateSnapshot = ::onGuestReceivedStateSnapshot,
        onGuestReceivedReceipt = { matchId, id -> board.receiveUnchangedBoardReceipt(matchId, id) },
        onGuestReceivedAppliedAction = { board.receiveAppliedAction(it) },
        onGuestReceivedRoomSnapshot = { room, returnToRoom, closed ->
            lobby.receiveRoomSnapshot(room, returnToRoom, closed)
        },
        onGuestConnectedToHost = ::onGuestConnectedToHost,
        onPeerElapsedTimeSynced = { board.syncElapsedTime(it) },
        onAutoYieldedResumeHostToPeer = { invite -> scope.launch { acceptIncomingInvite(invite) } },
        onHostResumeJoinRequested = ::handleHostResumeJoinRequest,
        onSupersededHostLaunchMatch = { board.discardSupersededMatch(it) }
    )

    private fun onHostPeerConnected(seatId: String) {
        scope.launch {
            lobby.roomEverHadConnectedGuests = true
            val active = board.current
            if (multiplayerManager.role.value == MultiplayerRole.HOST) {
                if (active != null && lobby.room?.phase == RoomPhase.IN_MATCH) {
                    val target = seatId.takeIf { it != localSeatPlayerId.value }
                    multiplayerManager.broadcastStateSnapshot(
                        matchState = active,
                        lastAckedClientActionIds = board.acknowledgedActions(),
                        targetSeatIdOnly = target,
                        undoDepth = board.currentUndoDepth()
                    )
                } else {
                    lobby.rebuildAndBroadcastHostRoomState()
                    if (_currentDestination.value == AppDestination.MULTIPLAYER_LOBBY) {
                        _currentDestination.value = AppDestination.GAME_ROOM
                    }
                }
            }
        }
    }

    private fun onGuestReceivedStateSnapshot(
        snapshot: MatchState,
        lastAckedClientActionIds: Map<String, String>,
        undoDepth: Int,
        clearPendingActions: Boolean
    ) {
        scope.launch {
            val authoritative = board.receiveGuestSnapshot(snapshot, lastAckedClientActionIds, undoDepth, clearPendingActions)
            lobby.resuming = false
            lobby.activeResumeTargetMatchId = null
            clearGuestSyncLoadingToken()
            lobby.enterMatch(authoritative, clearWarning = false)
            board.scheduleDebouncedSaveMatch(authoritative, immediate = true)
            if (_currentDestination.value != AppDestination.TABLETOP) {
                _currentDestination.value = AppDestination.TABLETOP
            }
        }
    }

    private fun onGuestConnectedToHost(assignedSeatPlayerId: String) {
        scope.launch {
            val isResumingRoom = lobby.resuming ||
                !lobby.activeResumeTargetMatchId.isNullOrBlank() ||
                !lobby.room?.resumedMatchId.isNullOrBlank()
            if (isResumingRoom) {
                lobby.setReady(true)
                lobby.sendLocalGuestDeckAndRoomStatusToHost(updateDeck = false)
                if (_currentDestination.value == AppDestination.MULTIPLAYER_LOBBY) {
                    _currentDestination.value = AppDestination.GAME_ROOM
                }
                return@launch
            }
            lobby.sendLocalGuestDeckAndRoomStatusToHost(updateDeck = true)
            val active = board.current
            if (active != null && lobby.room?.phase == RoomPhase.IN_MATCH) {
                val guestCards = lobby.buildLocalSessionCardPool(assignedSeatPlayerId)
                val joinAction = GameAction.JoinSeat(
                    playerId = assignedSeatPlayerId,
                    playerName = friends.localPlayerDisplayName.value.trim().ifEmpty { "Guest" },
                    deckCards = guestCards,
                    startingLife = lobby.startingLife,
                    startingHandSize = lobby.room?.startingHandSize ?: 7,
                    replaceDeckIfFreshSeat = true,
                    friendCode = localFriendCode.value.takeIf { it.isNotEmpty() }
                )
                multiplayerManager.sendActionRequestToHost(joinAction)
            } else if (_currentDestination.value == AppDestination.MULTIPLAYER_LOBBY) {
                _currentDestination.value = AppDestination.GAME_ROOM
            }
        }
    }

    fun updateLocalTabletopPresence(isPresent: Boolean) {
        if (isPresent && !settings.appSettings.value.hasStartedFirstMatch) {
            settings.updateAppSettings { it.copy(hasStartedFirstMatch = true) }
        }
        board.updatePresence(isPresent)
    }

    private fun clearGuestSyncLoadingToken() {
        val token = guestSyncLoadingToken ?: return
        guestSyncLoadingToken = null
        loading.end(token)
    }

    fun navigateTo(destination: AppDestination) {
        if (destination != AppDestination.TABLETOP) {
            updateLocalTabletopPresence(false)
        }
        if (destination == AppDestination.HOME) {
            board.refreshSavedMatches()
            decks.refreshSavedDecks()
        }
        _currentDestination.value = destination
    }

    fun openDeckBuilderWithActiveDeck() {
        if (_currentDestination.value == AppDestination.GAME_ROOM) {
            leaveGameRoomToLobby()
        }
        returnToRoomFromDeckBuilder = false
        _oracleInitialTab.value = 1
        _currentDestination.value = AppDestination.ORACLE_TOOLS
    }

    fun openDeckBuilderWithSavedDeck(deck: SavedDeck) {
        if (_currentDestination.value == AppDestination.GAME_ROOM) {
            leaveGameRoomToLobby()
        }
        returnToRoomFromDeckBuilder = false
        decks.editor.loadSavedDeckIntoEditor(deck)
        _oracleInitialTab.value = 1
        _currentDestination.value = AppDestination.ORACLE_TOOLS
    }

    fun navigateBackFromOracleTools() {
        if (returnToRoomFromDeckBuilder && multiplayerRole.value != MultiplayerRole.SOLO) {
            returnToRoomFromDeckBuilder = false
            _currentDestination.value = AppDestination.GAME_ROOM
        } else {
            returnToRoomFromDeckBuilder = false
            selectTabDestination(AppDestination.HOME)
        }
    }

    fun setOracleTab(tabIndex: Int) {
        _oracleInitialTab.value = tabIndex.coerceIn(0, 1)
    }

    fun inviteAndConnectFriend(friend: SavedFriend) {
        if (multiplayerRole.value == MultiplayerRole.SOLO || lobby.room == null) {
            openHostRoom(startingLife = lobby.startingLife)
        } else if (_currentDestination.value != AppDestination.GAME_ROOM &&
            _currentDestination.value != AppDestination.TABLETOP
        ) {
            _currentDestination.value = AppDestination.GAME_ROOM
        }
        multiplayerManager.inviteAndConnectFriend(
            friendCode = friend.friendCode,
            friendName = friend.displayName,
            matchId = board.current?.matchId
        )
    }

    fun acceptIncomingInvite(invite: IncomingMatchInvite) {
        lobby.resetSeatTracking()
        val isResumingInvite = !invite.resumedMatchId.isNullOrBlank()
        lobby.resuming = isResumingInvite && !invite.hostIsLiveInMatch
        lobby.activeResumeTargetMatchId = invite.resumedMatchId
        lobby.setReady(isResumingInvite)

        if (isResumingInvite) {
            if (!invite.hostIsLiveInMatch) {
                // Host is in PRE_MATCH Resume Room — clear stale local preview and show Resume Room
                board.current = null
            } else if (board.current?.matchId != invite.resumedMatchId) {
                board.current = null
            }
            lobby.room = LobbyRoomState(
                roomId = invite.roomId,
                phase = if (invite.hostIsLiveInMatch) RoomPhase.IN_MATCH else RoomPhase.PRE_MATCH,
                hostSeatPlayerId = invite.hostSeatPlayerId,
                resumedMatchId = invite.resumedMatchId,
                resumedStateVersion = invite.resumedStateVersion,
                resumedTurnNumber = invite.resumedTurnNumber,
                resumedLastUpdatedTimestamp = invite.resumedLastUpdatedMs
            )
        }

        if (invite.hostIsLiveInMatch) {
            // Host is already live on the tabletop — show syncing spinner and request fresh board snapshot
            clearGuestSyncLoadingToken()
            val syncToken = loading.begin(
                kind = AppLoadingKind.MATCH,
                title = "Reconnecting to Match",
                subtitle = "Syncing live board from ${invite.hostDisplayName}..."
            )
            guestSyncLoadingToken = syncToken
            if (board.current == null) {
                _currentDestination.value = AppDestination.GAME_ROOM
            }
            scope.launch {
                delay(1_500L)
                if (guestSyncLoadingToken == syncToken && multiplayerRole.value == MultiplayerRole.GUEST) {
                    multiplayerManager.requestFullSyncFromHost()
                }
                delay(2_000L)
                if (guestSyncLoadingToken == syncToken && multiplayerRole.value == MultiplayerRole.GUEST) {
                    multiplayerManager.requestFullSyncFromHost()
                }
                delay(6_500L)
                if (guestSyncLoadingToken == syncToken) {
                    clearGuestSyncLoadingToken()
                }
            }
        } else if (isResumingInvite || _currentDestination.value != AppDestination.TABLETOP) {
            _currentDestination.value = AppDestination.GAME_ROOM
        }

        multiplayerManager.acceptIncomingFriendInvite(invite)
    }

    fun dismissIncomingInvite() {
        multiplayerManager.dismissIncomingInvite()
    }

    fun openHostLobby(startingLife: Int = 40) {
        lobby.startingLife = startingLife
        multiplayerManager.pingSavedFriends(friends.savedFriends.value)
        _currentDestination.value = AppDestination.MULTIPLAYER_LOBBY
    }

    fun openHostRoom(startingLife: Int = lobby.startingLife) {
        lobby.resetSeatTracking()
        lobby.activeResumeTargetMatchId = null
        lobby.resetRoomHistory()
        board.clearGuestPrediction()
        board.resetHostAcknowledgements()
        lobby.dismissIncomingRoomMessagePopup()
        lobby.resuming = false
        lobby.startingLife = startingLife
        board.current = null
        multiplayerManager.startHostSession(hostSeatPlayerId = LOCAL_PLAYER_ID)
        multiplayerManager.pingSavedFriends(friends.savedFriends.value)
        lobby.room = LobbyRoomState(
            roomId = multiplayerManager.currentRoomId() ?: "room_${localFriendCode.value.ifEmpty { "host" }}",
            phase = RoomPhase.PRE_MATCH,
            startingLife = startingLife,
            startingHandSize = 7,
            startingPlayerRule = StartingPlayerRule.RANDOM,
            hostSeatPlayerId = LOCAL_PLAYER_ID
        )
        scope.launch {
            lobby.refreshLocalDeckSummaryAndSyncRoom(deckChanged = false)
            lobby.rebuildAndBroadcastHostRoomState()
        }
        _currentDestination.value = AppDestination.GAME_ROOM
    }

    fun enterGameRoom() {
        val activeMatch = board.current
        if (multiplayerRole.value == MultiplayerRole.SOLO || lobby.room == null) {
            if (_currentDestination.value == AppDestination.TABLETOP &&
                activeMatch != null &&
                activeMatch.isMultiplayerMatch
            ) {
                openSavedMatchInHostLobby(activeMatch.matchId)
            } else {
                openHostRoom(startingLife = lobby.startingLife)
            }
        } else {
            multiplayerManager.pingSavedFriends(friends.savedFriends.value)
            _currentDestination.value = AppDestination.GAME_ROOM
        }
    }

    /**
     * Returns directly to the active live multiplayer tabletop without re-creating the match
     * or minting a duplicate `matchId`.
     */
    fun returnToActiveMultiplayerMatch() {
        val active = board.current
        val role = multiplayerRole.value
        if (active == null || !active.isMultiplayerMatch) {
            enterGameRoom()
            return
        }
        when (role) {
            MultiplayerRole.HOST -> {
                lobby.enterMatch(active, clearWarning = false)
                multiplayerManager.updateLiveHostedMatchMetadata(active, isLiveInMatch = true)
                multiplayerManager.broadcastStateSnapshot(
                    matchState = active,
                    lastAckedClientActionIds = board.acknowledgedActions(),
                    undoDepth = board.currentUndoDepth()
                )
                multiplayerManager.pingSavedFriends(friends.savedFriends.value)
                _currentDestination.value = AppDestination.TABLETOP
            }
            MultiplayerRole.GUEST -> {
                _currentDestination.value = AppDestination.TABLETOP
                board.requestBoardSyncFromHost()
            }
            MultiplayerRole.SOLO -> {
                smartResumeMultiplayerMatch(active.matchId)
            }
        }
    }

    private fun closeLocalRoomAndReturnToLobby() {
        updateLocalTabletopPresence(false)
        lobby.resetSeatTracking()
        lobby.activeResumeTargetMatchId = null
        lobby.resetRoomHistory()
        board.clearGuestPrediction()
        lobby.dismissIncomingRoomMessagePopup()
        clearGuestSyncLoadingToken()
        returnToRoomFromDeckBuilder = false
        lobby.setReady(false)
        lobby.room = null
        lobby.resuming = false
        if (_currentDestination.value != AppDestination.TABLETOP) {
            board.current = null
        }
        multiplayerManager.disconnectAllAndResetToSolo()
        multiplayerManager.pingSavedFriends(friends.savedFriends.value)
        board.refreshSavedMatches()
        if (_currentDestination.value == AppDestination.GAME_ROOM) {
            _currentDestination.value = AppDestination.MULTIPLAYER_LOBBY
        }
    }

    fun leaveGameRoomToLobby() {
        val currentRole = multiplayerRole.value
        val currentRoom = lobby.room
        if (currentRole == MultiplayerRole.GUEST) {
            multiplayerManager.sendGuestRoomUpdateToHost(
                NetworkEnvelope.GuestRoomUpdate(
                    senderPlayerId = localSeatPlayerId.value,
                    displayName = friends.localPlayerDisplayName.value.trim().ifEmpty { "Guest" },
                    leaveRoom = true,
                    senderFriendCode = localFriendCode.value.takeIf { it.isNotEmpty() }
                )
            )
        } else if (currentRole == MultiplayerRole.HOST && currentRoom != null) {
            multiplayerManager.broadcastRoomStateSnapshot(
                roomState = currentRoom,
                roomClosed = true
            )
        }
        closeLocalRoomAndReturnToLobby()
        _currentDestination.value = AppDestination.MULTIPLAYER_LOBBY
    }

    fun selectTabDestination(destination: AppDestination) {
        if (_currentDestination.value == destination) return
        if (destination != AppDestination.TABLETOP) {
            updateLocalTabletopPresence(false)
        }
        returnToRoomFromDeckBuilder = false
        when (destination) {
            AppDestination.MULTIPLAYER_LOBBY -> {
                board.refreshSavedMatches()
                multiplayerManager.pingSavedFriends(friends.savedFriends.value)
                _currentDestination.value = AppDestination.MULTIPLAYER_LOBBY
            }
            AppDestination.GAME_ROOM -> {
                enterGameRoom()
            }
            AppDestination.HOME -> {
                board.refreshSavedMatches()
                decks.refreshSavedDecks()
                _currentDestination.value = AppDestination.HOME
            }
            AppDestination.ORACLE_TOOLS -> {
                _currentDestination.value = AppDestination.ORACLE_TOOLS
            }
            AppDestination.TABLETOP -> {
                _currentDestination.value = AppDestination.TABLETOP
            }
        }
    }

    /**
     * Opens a saved P2P match as the Host (supports flexible 2–4P host-swap!).
     * Resolves this device's persistent seat via `friendCode` (never blindly assuming `players[0]`),
     * preserves original clockwise turn order, and automatically invites the other saved players.
     */
    fun openSavedMatchInHostLobby(
        matchId: String,
        explicitSeatPlayerId: String? = null
    ) {
        scope.launch {
            val token = loading.begin(
                kind = AppLoadingKind.MATCH,
                title = "Loading Saved Match",
                subtitle = "Preparing multiplayer room..."
            )
            try {
                val loaded = persistenceRepository.loadMatch(matchId) ?: return@launch
                val resolvedHostSeatId = if (!explicitSeatPlayerId.isNullOrBlank() &&
                    loaded.playerById(explicitSeatPlayerId) != null
                ) {
                    explicitSeatPlayerId
                } else {
                    when (
                        val res = MatchResumeCoordinator.resolveLocalSeatForSavedMatch(
                            matchState = loaded,
                            localFriendCode = localFriendCode.value,
                            localDisplayName = friends.localPlayerDisplayName.value
                        )
                    ) {
                        is LocalSeatResolution.Resolved -> res.seat.playerId
                        is LocalSeatResolution.Ambiguous -> {
                            _pendingResumeSeatSelectionMatch.value = loaded
                            return@launch
                        }
                    }
                }

                _pendingResumeSeatSelectionMatch.value = null
                val plan = MatchResumeCoordinator.buildResumedHostSeatPlan(
                    matchState = loaded,
                    hostSeatPlayerId = resolvedHostSeatId,
                    localFriendCode = localFriendCode.value,
                    localDisplayName = friends.localPlayerDisplayName.value.trim().takeIf { it.isNotEmpty() }
                ) ?: return@launch

                lobby.resetSeatTracking()
                lobby.activeResumeTargetMatchId = loaded.matchId
                lobby.resetRoomHistory()

                board.setClock(plan.updatedMatchState.matchId, plan.updatedMatchState.elapsedMatchSeconds)
                board.current = plan.updatedMatchState
                lobby.resuming = true

                val guestPeerSeats = plan.guestSeats.map { seat ->
                    val cleanCode = seat.friendCode?.let { FriendsRepository.normalizeFriendCode(it) }
                        ?.takeIf { it.isNotEmpty() }
                    PeerSeatState(
                        seatPlayerId = seat.playerId,
                        seatName = if (cleanCode != null) "${seat.name} ($cleanCode)" else seat.name,
                        friendCode = cleanCode
                    )
                }

                multiplayerManager.startHostSession(
                    existingSeats = guestPeerSeats,
                    explicitRoomId = "room_${plan.updatedMatchState.matchId}",
                    hostSeatPlayerId = plan.hostSeat.playerId,
                    resumedMatchId = plan.updatedMatchState.matchId,
                    resumedStateVersion = plan.updatedMatchState.stateVersion,
                    resumedTurnNumber = plan.updatedMatchState.turnNumber,
                    resumedLastUpdatedMs = plan.updatedMatchState.lastUpdatedTimestamp
                )
                multiplayerManager.pingSavedFriends(friends.savedFriends.value)

                lobby.room = LobbyRoomState(
                    roomId = "room_${plan.updatedMatchState.matchId}",
                    phase = RoomPhase.PRE_MATCH,
                    startingLife = plan.hostSeat.life,
                    startingHandSize = 7,
                    startingPlayerRule = StartingPlayerRule.SEAT,
                    designatedFirstPlayerId = plan.updatedMatchState.activePlayerId,
                    hostSeatPlayerId = plan.hostSeat.playerId,
                    resumedMatchId = plan.updatedMatchState.matchId,
                    resumedStateVersion = plan.updatedMatchState.stateVersion,
                    resumedTurnNumber = plan.updatedMatchState.turnNumber,
                    resumedLastUpdatedTimestamp = plan.updatedMatchState.lastUpdatedTimestamp
                )
                lobby.rebuildAndBroadcastHostRoomState()
                _currentDestination.value = AppDestination.GAME_ROOM

                // Proactively send resume invites to all other players in the saved pod whose friendCode is known!
                for (guestSeat in plan.guestSeats) {
                    val code = guestSeat.friendCode?.let { FriendsRepository.normalizeFriendCode(it) }
                        ?.takeIf { it.isNotEmpty() } ?: continue
                    multiplayerManager.inviteAndConnectFriend(
                        friendCode = code,
                        friendName = guestSeat.name,
                        matchId = plan.updatedMatchState.matchId,
                        preferredSeatPlayerId = guestSeat.playerId
                    )
                }
            } finally {
                loading.end(token)
            }
        }
    }

    fun confirmPendingResumeSeatSelection(seatPlayerId: String) {
        val pending = _pendingResumeSeatSelectionMatch.value ?: return
        _pendingResumeSeatSelectionMatch.value = null
        openSavedMatchInHostLobby(matchId = pending.matchId, explicitSeatPlayerId = seatPlayerId)
    }

    fun dismissPendingResumeSeatSelection() {
        _pendingResumeSeatSelectionMatch.value = null
    }

    /**
     * Dead-simple 1-tap "Resume Match / Reconnect" entry point!
     * Players never need to guess whether to Host or Join:
     * 1. If an invite for [matchId] is already waiting -> accept immediately.
     * 2. If an online friend is already live-hosting [matchId] (in Tabletop OR in a Resume Room with
     *    an equal/newer save) -> join them automatically as Client.
     * 3. Otherwise -> open the Resume Room as Host, proactively invite pod peers, and automatically
     *    yield if another peer is live-hosting or also tapped Resume with a fresher save / priority code.
     */
    fun smartResumeMultiplayerMatch(matchId: String) {
        scope.launch {
            when (
                MatchResumeCoordinator.resolveSmartResumeLocalAction(
                    requestedMatchId = matchId,
                    role = multiplayerRole.value,
                    roomPhase = lobby.room?.phase,
                    activeMatchId = board.current?.matchId,
                    isResumingMatch = lobby.resuming,
                    guestStatus = guestStatus.value
                )
            ) {
                SmartResumeLocalAction.RETURN_TO_LIVE_TABLETOP -> {
                    returnToActiveMultiplayerMatch()
                    return@launch
                }
                SmartResumeLocalAction.RETURN_TO_ACTIVE_RESUME_ROOM -> {
                    multiplayerManager.pingSavedFriends(friends.savedFriends.value)
                    _currentDestination.value = AppDestination.GAME_ROOM
                    return@launch
                }
                SmartResumeLocalAction.NEGOTIATE_NEW_SESSION -> Unit
            }

            val pendingInvite = incomingInvite.value
            if (pendingInvite != null && pendingInvite.resumedMatchId == matchId) {
                acceptIncomingInvite(pendingInvite)
                return@launch
            }

            val hostingPeer = onlineFriends.value.values
                .filter { it.isOnline && it.hostingResumedMatchId == matchId }
                .sortedWith(
                    compareByDescending<FriendOnlineStatus> { it.hostingIsLiveInMatch }
                        .thenByDescending { it.hostingStateVersion }
                        .thenByDescending { it.hostingTurnNumber }
                        .thenByDescending { it.hostingLastUpdatedMs }
                )
                .firstOrNull()

            if (hostingPeer != null) {
                val localSummary = board.savedMatches.value.firstOrNull { it.matchId == matchId }
                val shouldJoinPeer = MatchResumeCoordinator.shouldJoinPeerOnSmartResume(
                    localVersion = localSummary?.stateVersion ?: 0L,
                    localTurn = localSummary?.turnNumber ?: 0,
                    localTimestamp = localSummary?.lastUpdatedTimestamp ?: 0L,
                    peerVersion = hostingPeer.hostingStateVersion,
                    peerTurn = hostingPeer.hostingTurnNumber,
                    peerTimestamp = hostingPeer.hostingLastUpdatedMs,
                    peerIsLiveInMatch = hostingPeer.hostingIsLiveInMatch
                )
                if (shouldJoinPeer) {
                    joinSavedMatchAsClient(
                        matchId = matchId,
                        preferredHostFriendCode = hostingPeer.friendCode
                    )
                    return@launch
                }
            }

            openSavedMatchInHostLobby(matchId)
        }
    }

    /**
     * Enters Client "Join Resume" mode for a saved P2P match without forcing this device to Host.
     * If a peer is already hosting or an invite is waiting for [matchId], joins immediately;
     * otherwise broadcasts a resume join request to the pod and waits cleanly.
     */
    fun joinSavedMatchAsClient(
        matchId: String,
        preferredHostFriendCode: String? = null
    ) {
        scope.launch {
            val pendingInvite = incomingInvite.value
            if (pendingInvite != null && pendingInvite.resumedMatchId == matchId) {
                acceptIncomingInvite(pendingInvite)
                return@launch
            }

            val loaded = persistenceRepository.loadMatch(matchId)
            lobby.activeResumeTargetMatchId = matchId
            lobby.resuming = true

            val myCode = localFriendCode.value
            val peerCodes = buildSet {
                if (!preferredHostFriendCode.isNullOrBlank()) {
                    add(FriendsRepository.normalizeFriendCode(preferredHostFriendCode))
                }
                loaded?.players?.forEach { p ->
                    val c = p.friendCode?.let { FriendsRepository.normalizeFriendCode(it) }.orEmpty()
                    if (c.isNotEmpty() && !c.equals(myCode, ignoreCase = true)) {
                        add(c)
                    }
                }
                // Fallback for legacy pre-fix saves without friendCodes on PlayerState: ping confirmed friends
                if (isEmpty()) {
                    friends.savedFriends.value
                        .filter { it.status == FriendRelationStatus.CONFIRMED }
                        .forEach { add(it.friendCode) }
                }
            }

            multiplayerManager.startWaitingToJoinResumedMatch(
                matchId = matchId,
                peerFriendCodes = peerCodes,
                localStateVersion = loaded?.stateVersion ?: 0L,
                localTurnNumber = loaded?.turnNumber ?: 0,
                localLastUpdatedMs = loaded?.lastUpdatedTimestamp ?: 0L
            )
            multiplayerManager.pingSavedFriends(friends.savedFriends.value)
        }
    }

    fun cancelWaitingToJoinResumedMatch() {
        multiplayerManager.cancelWaitingToJoinResumedMatch()
        if (multiplayerRole.value == MultiplayerRole.SOLO) {
            lobby.activeResumeTargetMatchId = null
            lobby.resuming = false
        }
    }

    fun reinviteResumedMatchSeat(seatPlayerId: String) {
        if (multiplayerRole.value != MultiplayerRole.HOST) return
        val match = board.current ?: return
        val seat = match.playerById(seatPlayerId) ?: return
        val code = seat.friendCode
            ?: hostSeats.value.firstOrNull { it.seatPlayerId == seatPlayerId }?.friendCode
            ?: return
        multiplayerManager.inviteAndConnectFriend(
            friendCode = code,
            friendName = seat.name,
            matchId = match.matchId,
            preferredSeatPlayerId = seatPlayerId
        )
    }

    private fun handleHostResumeJoinRequest(
        friendCode: String,
        displayName: String,
        matchId: String
    ) {
        scope.launch {
            if (multiplayerRole.value != MultiplayerRole.HOST) return@launch
            val match = board.current ?: return@launch
            if (match.matchId != matchId) return@launch

            val isLiveInMatch = lobby.room?.phase == RoomPhase.IN_MATCH
            if (!lobby.resuming && !isLiveInMatch) return@launch

            if (isLiveInMatch) {
                multiplayerManager.updateLiveHostedMatchMetadata(match, isLiveInMatch = true)
            }

            val hostSeatId = localSeatPlayerId.value
            val assignedBySeat = hostSeats.value
                .filter { !it.friendCode.isNullOrBlank() }
                .associate { it.seatPlayerId to it.friendCode!! }

            when (
                val res = MatchResumeCoordinator.resolveIncomingGuestSeat(
                    matchState = match,
                    hostSeatPlayerId = hostSeatId,
                    hostFriendCode = localFriendCode.value,
                    guestFriendCode = friendCode,
                    guestDisplayName = displayName,
                    claimedSeatId = null,
                    assignedFriendCodesBySeat = assignedBySeat
                )
            ) {
                is IncomingGuestSeatResolution.Assigned -> {
                    multiplayerManager.inviteAndConnectFriend(
                        friendCode = friendCode,
                        friendName = displayName.ifBlank { res.seat.name },
                        matchId = match.matchId,
                        preferredSeatPlayerId = res.seat.playerId
                    )
                }
                is IncomingGuestSeatResolution.Rejected -> {
                    lobby.resumeConflictMessage = res.reason
                    if (!isLiveInMatch) {
                        lobby.appendRoomChatOnHost(
                            senderName = "Room",
                            text = "⛔ ${res.reason}",
                            isSystemEvent = true
                        )
                        lobby.rebuildAndBroadcastHostRoomState()
                    }
                }
            }
        }
    }

    fun disconnectMultiplayerAndReturnHome() {
        lobby.disconnect()
        clearGuestSyncLoadingToken()
        multiplayerManager.disconnectAllAndResetToSolo()
        board.refreshSavedMatches()
        decks.refreshSavedDecks()
        _currentDestination.value = AppDestination.HOME
    }

    fun launchHostMultiplayerMatch() {
        // A Guest never creates its own match — it joins the Host's board.
        if (multiplayerRole.value == MultiplayerRole.GUEST) {
            if (board.current != null) {
                _currentDestination.value = AppDestination.TABLETOP
            } else {
                clearGuestSyncLoadingToken()
                val syncToken = loading.begin(
                    kind = AppLoadingKind.MATCH,
                    title = "Joining Match",
                    subtitle = "Syncing board state from Host..."
                )
                guestSyncLoadingToken = syncToken
                multiplayerManager.requestFullSyncFromHost()
                scope.launch {
                    delay(8_000L)
                    if (guestSyncLoadingToken == syncToken) {
                        clearGuestSyncLoadingToken()
                    }
                }
            }
            return
        }
        if (matchLaunchJob?.isActive == true) return
        matchLaunchJob = scope.launch {
            val isResuming = MatchResumeCoordinator.shouldContinueExistingMatchOnLaunch(
                roomPhase = lobby.room?.phase,
                isResumingMatch = lobby.resuming,
                activeMatch = board.current
            )
            val token = loading.begin(
                kind = AppLoadingKind.MATCH,
                title = if (isResuming) "Resuming Match" else "Launching Match",
                subtitle = if (isResuming) {
                    "Syncing saved board with pod..."
                } else {
                    "Building decks & shuffling libraries..."
                }
            )
            try {
                board.beginHostLaunch()
                val hostSeatId = localSeatPlayerId.value
                if (isResuming) {
                    val baseResumed = board.current ?: return@launch
                    // Preserve exact original clockwise player order, stamp current hostPlayerId,
                    // and backfill any verified friendCodes onto PlayerState (upgrading legacy saves).
                    val seatById = hostSeats.value.associateBy { it.seatPlayerId }
                    val upgradedPlayers = baseResumed.players.map { player ->
                        if (player.playerId == hostSeatId) {
                            player.copy(
                                name = friends.localPlayerDisplayName.value.trim().ifEmpty { player.name },
                                friendCode = player.friendCode?.takeIf { it.isNotBlank() }
                                    ?: localFriendCode.value.takeIf { it.isNotEmpty() }
                            )
                        } else {
                            val connectedMeta = lobby.guestSeat(player.playerId)
                            val peerSeat = seatById[player.playerId]
                            player.copy(
                                name = connectedMeta?.displayName?.takeIf { it.isNotBlank() } ?: player.name,
                                friendCode = player.friendCode?.takeIf { it.isNotBlank() }
                                    ?: peerSeat?.friendCode?.takeIf { it.isNotBlank() }
                                    ?: connectedMeta?.friendCode?.takeIf { it.isNotBlank() }
                            )
                        }
                    }
                    val pendingJoinsSnapshot = board.pendingJoins()
                    val resumed = withContext(Dispatchers.Default) {
                        var state = baseResumed.copy(
                            players = upgradedPlayers,
                            hostPlayerId = hostSeatId,
                            isMultiplayerMatch = true
                        )
                        for (joinAction in pendingJoinsSnapshot) {
                            state = GameReducer.reduce(state, joinAction.copy(replaceDeckIfFreshSeat = false))
                        }
                        state
                    }
                    board.clearPendingJoins()
                    resumed.players.filter { it.playerId != hostSeatId }.forEach { board.markDeckInstalled(it.playerId) }
                    lobby.enterMatch(resumed)
                    board.current = resumed
                    multiplayerManager.updateLiveHostedMatchMetadata(resumed, isLiveInMatch = true)
                    multiplayerManager.broadcastStateSnapshot(resumed)
                    multiplayerManager.pingSavedFriends(friends.savedFriends.value)
                    board.scheduleDebouncedSaveMatch(resumed, immediate = true)
                    _currentDestination.value = AppDestination.TABLETOP
                    return@launch
                }

                val room = lobby.room
                val startingLife = room?.startingLife ?: lobby.startingLife
                val startingHandSize = room?.startingHandSize ?: 7

                val hostPlayer = PlayerState(
                    playerId = hostSeatId,
                    name = friends.localPlayerDisplayName.value.trim().ifEmpty { "Host" },
                    life = startingLife,
                    friendCode = localFriendCode.value.takeIf { it.isNotEmpty() },
                    seatColorIndex = 0
                )

                // Only launch connected guest seats (don't spawn ghost Goldfish bots for unused empty slots!)
                val allHostSeats = hostSeats.value
                val connectedOnly = allHostSeats.filter { it.status == PeerSeatStatus.CONNECTED }
                val seats = if (connectedOnly.isNotEmpty()) connectedOnly else allHostSeats

                val guestPlayers = seats.mapIndexed { idx, seat ->
                    val meta = lobby.guestSeat(seat.seatPlayerId)
                    val pendingJoin = board.pendingJoin(seat.seatPlayerId)
                    PlayerState(
                        playerId = seat.seatPlayerId,
                        name = meta?.displayName
                            ?: pendingJoin?.playerName
                            ?: "Player ${idx + 2}",
                        life = startingLife,
                        friendCode = seat.friendCode ?: meta?.friendCode,
                        seatColorIndex = (idx + 1) % 4
                    )
                }

                val allPlayers = listOf(hostPlayer) + guestPlayers
                val cardInstances = mutableListOf<CardInstance>()

                val hostPool = lobby.buildLocalSessionCardPool(hostSeatId)
                cardInstances.addAll(hostPool)

                for (seat in seats) {
                    val roomDeck = lobby.guestDeck(seat.seatPlayerId)
                    val pendingJoin = board.pendingJoin(seat.seatPlayerId)
                    val chosenGuestDeck = when {
                        !roomDeck.isNullOrEmpty() -> roomDeck
                        pendingJoin != null && pendingJoin.deckCards.isNotEmpty() -> pendingJoin.deckCards
                        else -> null
                    }
                    if (chosenGuestDeck != null) {
                        board.markDeckInstalled(seat.seatPlayerId)
                        cardInstances.addAll(
                            chosenGuestDeck.map {
                                it.copy(
                                    ownerId = seat.seatPlayerId,
                                    controllerId = seat.seatPlayerId
                                )
                            }
                        )
                    } else {
                        val oppCards = cardFactory.buildGoldfishOpponentCards().map {
                            it.copy(
                                instanceId = UUID.randomUUID().toString(),
                                ownerId = seat.seatPlayerId,
                                controllerId = seat.seatPlayerId
                            )
                        }
                        cardInstances.addAll(oppCards)
                    }
                }

                val resolvedStartingPlayerId = when (room?.startingPlayerRule ?: StartingPlayerRule.RANDOM) {
                    StartingPlayerRule.HOST -> hostSeatId
                    StartingPlayerRule.SEAT -> room?.designatedFirstPlayerId
                        ?.takeIf { cid -> allPlayers.any { it.playerId == cid } }
                        ?: hostSeatId
                    StartingPlayerRule.LAST_LOSER -> room?.lastLoserSeatId
                        ?.takeIf { cid -> allPlayers.any { it.playerId == cid } }
                        ?: allPlayers.random().playerId
                    StartingPlayerRule.RANDOM -> allPlayers.random().playerId
                }

                loading.update(token, subtitle = "Shuffling libraries & dealing hands...")
                val matchId = UUID.randomUUID().toString().take(8)
                val startAction = GameAction.StartMatch(
                    matchId = matchId,
                    players = allPlayers,
                    initialCards = cardInstances,
                    startingHandSize = startingHandSize,
                    randomSeed = System.currentTimeMillis(),
                    isMultiplayerMatch = true,
                    startingPlayerId = resolvedStartingPlayerId,
                    allowUndo = room?.allowUndo ?: true,
                    allowUndoDuringOtherTurns = room?.allowUndoDuringOtherTurns ?: true
                )
                val dummyInitial = MatchState(
                    matchId = matchId,
                    players = allPlayers,
                    activePlayerId = resolvedStartingPlayerId,
                    cards = emptyList(),
                    isMultiplayerMatch = true,
                    allowUndo = room?.allowUndo ?: true,
                    allowUndoDuringOtherTurns = room?.allowUndoDuringOtherTurns ?: true
                )

                val startedState = withContext(Dispatchers.Default) {
                    GameReducer.reduce(dummyInitial, startAction)
                }
                // If swapping decks in POST_MATCH right after an untouched Turn-1 launch, remove that
                // abandoned Turn-1 save so it doesn't clutter Saved Matches as a duplicate.
                val previousAbandonedMatch = board.current
                if (room?.phase == RoomPhase.POST_MATCH &&
                    previousAbandonedMatch != null &&
                    previousAbandonedMatch.isMultiplayerMatch &&
                    previousAbandonedMatch.matchId != startedState.matchId &&
                    previousAbandonedMatch.turnNumber <= 1 &&
                    previousAbandonedMatch.stateVersion <= 1L
                ) {
                    persistenceRepository.deleteMatch(previousAbandonedMatch.matchId)
                }
                board.clearPendingJoins()
                board.clearUndoHistory()
                board.setClock(startedState.matchId, 0L)
                lobby.enterMatch(startedState)
                board.current = startedState
                multiplayerManager.updateLiveHostedMatchMetadata(startedState, isLiveInMatch = true)
                // Broadcast FIRST so Guests immediately receive the board without waiting on SQLite!
                multiplayerManager.broadcastStateSnapshot(startedState)
                multiplayerManager.pingSavedFriends(friends.savedFriends.value)
                board.scheduleDebouncedSaveMatch(startedState, immediate = true)
                _currentDestination.value = AppDestination.TABLETOP
            } finally {
                loading.end(token)
            }
        }
    }

    fun startNewGoldfishMatch(startingLife: Int = 40, playerCount: Int = 2) {
        if (matchLaunchJob?.isActive == true) return
        multiplayerManager.disconnectAllAndResetToSolo()
        lobby.clearSoloChat()
        val clampedCount = playerCount.coerceIn(2, WebRtcMultiplayerManager.MAX_PLAYERS)
        matchLaunchJob = scope.launch {
            val token = loading.begin(
                kind = AppLoadingKind.MATCH,
                title = "Starting Solo Match",
                subtitle = "Building $clampedCount-player pod decks..."
            )
            try {
                val parsed = decks.parseForSoloMatch()

                val (allPlayers, cardInstances) = preparePracticeMatch(
                    parsed = parsed,
                    savedDecks = decks.savedDecks.value,
                    selectedOpponentDeckId = decks.selectedOpponentDeckId.value,
                    chosenCommanderName = decks.selectedCommanderName.value?.trim(),
                    startingLife = startingLife,
                    playerCount = clampedCount,
                    deckParser = deckParser,
                    cardFactory = cardFactory,
                    onLoadingDeck = { loading.update(token, subtitle = "Loading $it...") }
                )

                loading.update(token, subtitle = "Shuffling libraries & dealing hands...")
                val matchId = GOLDFISH_MATCH_ID
                persistenceRepository.listSavedMatches()
                    .filter { !it.isMultiplayerMatch && it.matchId != matchId }
                    .forEach { persistenceRepository.deleteMatch(it.matchId) }

                val startAction = GameAction.StartMatch(
                    matchId = matchId,
                    players = allPlayers,
                    initialCards = cardInstances,
                    startingHandSize = 7,
                    randomSeed = System.currentTimeMillis()
                )

                val dummyInitial = MatchState(
                    matchId = matchId,
                    players = allPlayers,
                    activePlayerId = LOCAL_PLAYER_ID,
                    cards = emptyList()
                )
                val startedState = withContext(Dispatchers.Default) {
                    GameReducer.reduce(dummyInitial, startAction)
                }
                board.clearUndoHistory()
                board.setClock(startedState.matchId, 0L)
                board.current = startedState
                persistenceRepository.saveMatch(startedState)
                board.refreshSavedMatches()
                _currentDestination.value = AppDestination.TABLETOP
            } finally {
                loading.end(token)
            }
        }
    }

    fun restartCurrentMatch(startingLifeOverride: Int? = null) {
        if (matchLaunchJob?.isActive == true) return
        val current = board.current ?: return
        if (multiplayerRole.value == MultiplayerRole.GUEST) return

        matchLaunchJob = scope.launch {
            val token = loading.begin(
                kind = AppLoadingKind.MATCH,
                title = "Restarting Match",
                subtitle = "Reshuffling libraries & dealing hands..."
            )
            try {
                val localChosenCmdTargets = cardFactory.parseCommanderNamesList(decks.selectedCommanderName.value)
                val localSeatId = localSeatPlayerId.value
                val (freshPlayers, rebuiltCards) = withContext(Dispatchers.Default) {
                    prepareRestart(current, startingLifeOverride, localSeatId, localChosenCmdTargets)
                }

                board.dispatchAction(
                    GameAction.StartMatch(
                        matchId = current.matchId,
                        players = freshPlayers,
                        initialCards = rebuiltCards,
                        startingHandSize = 7,
                        randomSeed = System.currentTimeMillis(),
                        isMultiplayerMatch = current.isMultiplayerMatch || multiplayerRole.value != MultiplayerRole.SOLO,
                        allowUndo = current.allowUndo,
                        allowUndoDuringOtherTurns = current.allowUndoDuringOtherTurns
                    )
                )
            } finally {
                loading.end(token)
            }
        }
    }

    fun resumeMatch(matchId: String) {
        if (matchLaunchJob?.isActive == true) return
        matchLaunchJob = scope.launch {
            val token = loading.begin(
                kind = AppLoadingKind.MATCH,
                title = "Resuming Match",
                subtitle = "Restoring saved battlefield..."
            )
            try {
                val loaded = persistenceRepository.loadMatch(matchId) ?: return@launch
                if (loaded.isMultiplayerMatch) {
                    smartResumeMultiplayerMatch(matchId)
                    return@launch
                }
                board.clearUndoHistory()
                board.setClock(loaded.matchId, loaded.elapsedMatchSeconds)
                board.current = loaded
                _currentDestination.value = AppDestination.TABLETOP
            } finally {
                loading.end(token)
            }
        }
    }
}
