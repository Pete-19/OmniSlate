package com.omnislate.app.ui.session

import com.omnislate.app.data.network.MultiplayerRole
import com.omnislate.app.data.network.NetworkEnvelope
import com.omnislate.app.data.network.WebRtcMultiplayerManager
import com.omnislate.app.data.persistence.MatchPersistenceRepository
import com.omnislate.app.data.persistence.MatchSummary
import com.omnislate.app.game.model.GameAction
import com.omnislate.app.game.model.GameLogEntry
import com.omnislate.app.game.model.GameReducer
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.MatchState
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Owns the live board, clock, optimistic guest actions, undo history and match saves. */
internal class MatchController(
    private val scope: CoroutineScope,
    private val persistenceRepository: MatchPersistenceRepository,
    private val multiplayerManager: WebRtcMultiplayerManager,
    private val isInMatchRoom: () -> Boolean,
    private val isTabletopActive: () -> Boolean
) {
    private val multiplayerRole = multiplayerManager.role
    private val localSeatPlayerId = multiplayerManager.localSeatPlayerId
    private val presentTabletopPlayerIds = multiplayerManager.presentTabletopPlayerIds

    private val pendingGuestJoinActions = ConcurrentHashMap<String, GameAction.JoinSeat>()

    // Low-latency sync bookkeeping:
    // - Guest tracks in-flight local actions to prevent optimistic rubber-banding on rapid taps
    // - Host tracks latest acked clientActionId per seat and debounces match saves after broadcasts
    private val pendingGuestActions = PendingGuestActions()
    private var guestAuthoritativeState: MatchState? = null
    private val hostReceipts = HostActionReceipts()
    val inFlightActionId = pendingGuestActions.inFlight
    val guestQueueFull = pendingGuestActions.full
    private var debouncedSaveJob: Job? = null
    private var debouncedSaveMatchId: String? = null

    // Seats (in the currently hosted match) whose library already holds the Guest's real deck,
    // so repeated JoinSeat packets never reshuffle / redeal that Guest's cards.
    private val seatsWithRealDeck = mutableSetOf<String>()

    private val _matchElapsedSeconds = MutableStateFlow(0L)
    val matchElapsedSeconds: StateFlow<Long> = _matchElapsedSeconds.asStateFlow()
    private var lastSyncedMatchIdForClock: String? = null

    private val _savedMatches = MutableStateFlow<List<MatchSummary>>(emptyList())
    val savedMatches: StateFlow<List<MatchSummary>> = _savedMatches.asStateFlow()

    private val _activeMatchState = MutableStateFlow<MatchState?>(null)
    val activeMatchState: StateFlow<MatchState?> = _activeMatchState.asStateFlow()

    val areAllPlayersPresent: StateFlow<Boolean> = combine(
        _activeMatchState,
        multiplayerRole,
        presentTabletopPlayerIds
    ) { match, role, presentIds ->
        isEveryMatchPlayerPresent(match, role, presentIds)
    }.stateIn(scope, SharingStarted.Eagerly, false)

    private fun isEveryMatchPlayerPresent(
        match: MatchState?,
        role: MultiplayerRole = multiplayerRole.value,
        presentIds: Set<String> = presentTabletopPlayerIds.value
    ): Boolean {
        if (match == null) return false
        val isMultiplayerSession = role != MultiplayerRole.SOLO || match.isMultiplayerMatch
        if (!isMultiplayerSession) return true
        if (match.players.isEmpty()) return false
        // Only active, non-conceded, non-exempt seats lock the tabletop when away
        val requiredPlayers = match.players.filter {
            it.playerId !in match.concededPlayerIds && it.playerId !in match.absentExemptPlayerIds
        }
        if (requiredPlayers.isEmpty()) return true
        return requiredPlayers.all { it.playerId in presentIds }
    }

    private fun resendPendingGuestActions() {
        if (multiplayerRole.value != MultiplayerRole.GUEST) return
        pendingGuestActions.next?.let { request ->
            multiplayerManager.sendActionRequestToHost(request.action, request.clientActionId)
        }
    }

    fun scheduleDebouncedSaveMatch(state: MatchState, immediate: Boolean = false) {
        val snapshot = state.withLiveClock()
        debouncedSaveJob?.cancel()
        debouncedSaveMatchId = state.matchId
        debouncedSaveJob = scope.launch {
            if (!immediate) {
                delay(1_200L)
            }
            persistenceRepository.saveMatch(snapshot)
            if (debouncedSaveMatchId == state.matchId) {
                debouncedSaveMatchId = null
            }
            if (immediate) {
                _savedMatches.value = persistenceRepository.listSavedMatches()
            }
        }
    }

    private val undoHistory = ArrayDeque<MatchState>()
    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    fun currentUndoDepth(): Int = synchronized(undoHistory) { undoHistory.size }

    private fun pushUndoSnapshot(snapshot: MatchState) {
        synchronized(undoHistory) {
            undoHistory.addLast(snapshot)
            _canUndo.value = undoHistory.isNotEmpty()
        }
    }

    fun clearUndoHistory() {
        synchronized(undoHistory) {
            undoHistory.clear()
            _canUndo.value = false
        }
    }

    fun refreshSavedMatches() {
        scope.launch {
            _savedMatches.value = persistenceRepository.listSavedMatches()
        }
    }

    /** Guest: ask the Host to re-send the full current board. */
    fun requestBoardSyncFromHost() {
        resendPendingGuestActions()
        multiplayerManager.requestFullSyncFromHost()
    }

    fun toggleAbsentPlayerExemption(playerId: String, exempt: Boolean) {
        if (multiplayerRole.value != MultiplayerRole.HOST) return
        val current = _activeMatchState.value ?: return
        val action = GameAction.SetPlayerAbsentExempt(playerId = playerId, exempt = exempt)
        val stampedCurrent = current.copy(elapsedMatchSeconds = _matchElapsedSeconds.value)
        val updated = GameReducer.reduce(stampedCurrent, action)
        _activeMatchState.value = updated
        if (isInMatchRoom()) {
            multiplayerManager.updateLiveHostedMatchMetadata(updated, isLiveInMatch = true)
        }
        multiplayerManager.broadcastAppliedAction(
            matchId = updated.matchId,
            actorPlayerId = localSeatPlayerId.value,
            action = action,
            elapsedMatchSeconds = updated.elapsedMatchSeconds
        )
        scheduleDebouncedSaveMatch(updated, immediate = true)
    }

    fun handleIncomingGuestActionOnHost(
        senderPlayerId: String,
        action: GameAction,
        clientActionId: String? = null
    ) {
        scope.launch {
            val current = _activeMatchState.value
            if (current == null) {
                if (action is GameAction.JoinSeat && action.playerId == senderPlayerId) {
                    pendingGuestJoinActions[action.playerId] = action
                }
                return@launch
            }

            if (!hostReceipts.shouldApply(current, senderPlayerId, clientActionId, action)) {
                multiplayerManager.broadcastStateSnapshot(
                    matchState = current.withLiveClock(),
                    lastAckedClientActionIds = hostReceipts.latest(),
                    targetSeatIdOnly = senderPlayerId,
                    undoDepth = currentUndoDepth()
                )
                return@launch
            }

            val stampedCurrent = current.copy(elapsedMatchSeconds = _matchElapsedSeconds.value)
            if (action is GameAction.StartMatch) {
                clearUndoHistory()
                hostReceipts.clear()
            } else if (action !is GameAction.JoinSeat) {
                pushUndoSnapshot(stampedCurrent)
            }
            val updated = applyGuestActionOnHost(stampedCurrent, action)
            hostReceipts.record(senderPlayerId, clientActionId)
            _activeMatchState.value = updated
            if (isInMatchRoom()) {
                multiplayerManager.updateLiveHostedMatchMetadata(updated, isLiveInMatch = true)
            }

            // Broadcast IMMEDIATELY before disk persistence!
            // Routine actions use tiny AppliedAction deltas (~250 bytes); JoinSeat/StartMatch send full snapshot.
            if (action is GameAction.JoinSeat || action is GameAction.StartMatch) {
                multiplayerManager.broadcastStateSnapshot(
                    matchState = updated,
                    lastAckedClientActionIds = hostReceipts.latest(),
                    undoDepth = currentUndoDepth()
                )
                scheduleDebouncedSaveMatch(updated, immediate = true)
            } else {
                multiplayerManager.broadcastAppliedAction(
                    matchId = updated.matchId,
                    actorPlayerId = senderPlayerId,
                    action = action,
                    clientActionId = clientActionId,
                    elapsedMatchSeconds = updated.elapsedMatchSeconds,
                    undoDepth = currentUndoDepth()
                )
                val flushNow = action is GameAction.ConcedePlayer ||
                    (action is GameAction.AdvancePhase && action.passTurn)
                scheduleDebouncedSaveMatch(updated, immediate = flushNow)
            }
        }
    }

    /**
     * Applies a Guest's action on the authoritative Host. `JoinSeat` is special-cased so that:
     * - a Guest whose real deck is already in the match only updates their name (no reshuffle), and
     * - a Guest that joins after the Host launched replaces the placeholder deck in their seat.
     */
    private fun applyGuestActionOnHost(current: MatchState, action: GameAction): MatchState {
        if (action !is GameAction.JoinSeat) {
            return GameReducer.reduce(current, action)
        }
        val seatId = action.playerId
        if (seatId in seatsWithRealDeck || action.deckCards.isEmpty()) {
            return GameReducer.reduce(current, action.copy(replaceDeckIfFreshSeat = false))
        }
        val seatHasPlayedCards = current.cards.any {
            it.ownerId == seatId &&
                (it.zone == GameZone.BATTLEFIELD || it.zone == GameZone.GRAVEYARD || it.zone == GameZone.EXILE)
        }
        if (seatHasPlayedCards) {
            return GameReducer.reduce(current, action.copy(replaceDeckIfFreshSeat = false))
        }
        // Remove the placeholder cards so GameReducer loads + deals the Guest's real deck.
        seatsWithRealDeck.add(seatId)
        val withoutPlaceholder = current.copy(cards = current.cards.filterNot { it.ownerId == seatId })
        return GameReducer.reduce(withoutPlaceholder, action)
    }

    fun dispatchAction(action: GameAction) {
        val current = _activeMatchState.value ?: return
        val role = multiplayerRole.value
        val actorId = localSeatPlayerId.value
        val isMultiplayerSession = role != MultiplayerRole.SOLO || current.isMultiplayerMatch

        if (isMultiplayerSession &&
            !GameReducer.isActionAuthorized(
                state = current,
                actorPlayerId = actorId,
                action = action,
                isMultiplayer = true
            )
        ) {
            return
        }

        if (action is GameAction.StartMatch) {
            _matchElapsedSeconds.value = 0L
            multiplayerManager.updateLocalMatchElapsedSeconds(0L)
        }
        val stampedCurrent = current.copy(elapsedMatchSeconds = _matchElapsedSeconds.value)

        when (role) {
            MultiplayerRole.GUEST -> {
                // Optimistically update local UI + queue in-flight action so Host acks never rubber-band rapid taps!
                val clientActionId = UUID.randomUUID().toString().take(12)
                if (!pendingGuestActions.enqueue(clientActionId, action)) return
                if (guestAuthoritativeState == null) guestAuthoritativeState = stampedCurrent
                _activeMatchState.value = GameReducer.reduce(stampedCurrent, action)
                if (inFlightActionId.value == clientActionId) resendPendingGuestActions()
            }
            MultiplayerRole.HOST -> {
                if (action is GameAction.StartMatch) {
                    clearUndoHistory()
                } else if (action !is GameAction.JoinSeat) {
                    pushUndoSnapshot(stampedCurrent)
                }
                val updated = GameReducer.reduce(stampedCurrent, action)
                _activeMatchState.value = updated
                if (isInMatchRoom()) {
                    multiplayerManager.updateLiveHostedMatchMetadata(updated, isLiveInMatch = true)
                }
                // Broadcast FIRST (before SQLite write!) using tiny AppliedAction delta for routine moves
                if (action is GameAction.StartMatch || action is GameAction.JoinSeat) {
                    multiplayerManager.broadcastStateSnapshot(
                        matchState = updated,
                        lastAckedClientActionIds = hostReceipts.latest(),
                        undoDepth = currentUndoDepth()
                    )
                    scheduleDebouncedSaveMatch(updated, immediate = true)
                } else {
                    multiplayerManager.broadcastAppliedAction(
                        matchId = updated.matchId,
                        actorPlayerId = actorId,
                        action = action,
                        elapsedMatchSeconds = updated.elapsedMatchSeconds,
                        undoDepth = currentUndoDepth()
                    )
                    val flushNow = action is GameAction.ConcedePlayer ||
                        (action is GameAction.AdvancePhase && action.passTurn)
                    scheduleDebouncedSaveMatch(updated, immediate = flushNow)
                }
            }
            MultiplayerRole.SOLO -> {
                if (action is GameAction.StartMatch) {
                    clearUndoHistory()
                } else {
                    pushUndoSnapshot(stampedCurrent)
                }
                val updated = GameReducer.reduce(stampedCurrent, action)
                _activeMatchState.value = updated
                scheduleDebouncedSaveMatch(updated, immediate = false)
            }
        }
    }

    fun undoLastAction() {
        val current = _activeMatchState.value ?: return
        val role = multiplayerRole.value

        when (role) {
            MultiplayerRole.SOLO -> {
                val restored = synchronized(undoHistory) {
                    val prev = undoHistory.removeLastOrNull()
                    _canUndo.value = undoHistory.isNotEmpty()
                    prev
                } ?: return
                val nextVersion = maxOf(current.stateVersion, restored.stateVersion) + 1L
                val updated = restored.copy(
                    stateVersion = nextVersion,
                    elapsedMatchSeconds = _matchElapsedSeconds.value,
                    lastUpdatedTimestamp = System.currentTimeMillis()
                )
                _activeMatchState.value = updated
                scheduleDebouncedSaveMatch(updated, immediate = true)
            }
            MultiplayerRole.HOST -> {
                if (!current.canPlayerUndo(localSeatPlayerId.value, isMultiplayer = true)) return
                performHostUndo(requestedByPlayerId = localSeatPlayerId.value)
            }
            MultiplayerRole.GUEST -> {
                if (!_canUndo.value || pendingGuestActions.next != null) return
                if (!current.canPlayerUndo(localSeatPlayerId.value, isMultiplayer = true)) return
                multiplayerManager.sendUndoRequestToHost()
            }
        }
    }

    fun performHostUndo(requestedByPlayerId: String) {
        val current = _activeMatchState.value ?: return
        if (multiplayerRole.value != MultiplayerRole.HOST) return
        if (!current.canPlayerUndo(requestedByPlayerId, isMultiplayer = true)) return

        val restored = synchronized(undoHistory) {
            val prev = undoHistory.removeLastOrNull()
            _canUndo.value = undoHistory.isNotEmpty()
            prev
        } ?: return

        val now = System.currentTimeMillis()
        val actorName = current.playerById(requestedByPlayerId)?.name
            ?: restored.playerById(requestedByPlayerId)?.name
            ?: "Player"
        val undoLogEntry = GameLogEntry(
            id = UUID.randomUUID().toString(),
            turnNumber = restored.turnNumber,
            phase = restored.currentPhase,
            actorName = actorName,
            message = "$actorName undid the last action",
            timestamp = now,
            matchElapsedSeconds = _matchElapsedSeconds.value
        )
        val nextVersion = maxOf(current.stateVersion, restored.stateVersion) + 1L
        val restoredForSync = restored.copy(
            hostPlayerId = current.hostPlayerId ?: restored.hostPlayerId,
            allowUndo = current.allowUndo,
            allowUndoDuringOtherTurns = current.allowUndoDuringOtherTurns,
            stateVersion = nextVersion,
            elapsedMatchSeconds = _matchElapsedSeconds.value,
            lastUpdatedTimestamp = now,
            actionLog = (restored.actionLog + undoLogEntry).takeLast(120)
        )

        _activeMatchState.value = restoredForSync
        if (isInMatchRoom()) {
            multiplayerManager.updateLiveHostedMatchMetadata(restoredForSync, isLiveInMatch = true)
        }
        multiplayerManager.broadcastStateSnapshot(
            matchState = restoredForSync,
            lastAckedClientActionIds = hostReceipts.latest(),
            undoDepth = currentUndoDepth(),
            clearPendingActions = true
        )
        scheduleDebouncedSaveMatch(restoredForSync, immediate = true)
    }

    fun deleteSavedMatch(matchId: String) {
        scope.launch {
            if (debouncedSaveMatchId == matchId) {
                debouncedSaveJob?.cancel()
                debouncedSaveJob = null
                debouncedSaveMatchId = null
            }
            if (guestAuthoritativeState?.matchId == matchId) {
                guestAuthoritativeState = null
            }
            if (_activeMatchState.value?.matchId == matchId) {
                _activeMatchState.value = null
            }
            persistenceRepository.deleteMatch(matchId)
            refreshSavedMatches()
        }
    }

    // Stamping a read keeps saves, reconnect snapshots and room transitions current without
    // publishing a new board. A pending save for another match must keep its own clock.
    private fun MatchState.withLiveClock(): MatchState {
        val seconds = _matchElapsedSeconds.value
        if (matchId != lastSyncedMatchIdForClock || elapsedMatchSeconds >= seconds) return this
        return copy(elapsedMatchSeconds = seconds)
    }

    var current: MatchState?
        get() = _activeMatchState.value?.withLiveClock()
        set(value) { _activeMatchState.value = value }

    fun startClock() {
        scope.launch {
            while (true) {
                delay(1_000L)
                val active = _activeMatchState.value
                if (isTabletopActive() && active != null) {
                    val nextElapsed = _matchElapsedSeconds.value + 1L
                    _matchElapsedSeconds.value = nextElapsed
                    multiplayerManager.updateLocalMatchElapsedSeconds(nextElapsed)
                }
            }
        }
    }

    fun setClock(matchId: String, elapsedSeconds: Long) {
        lastSyncedMatchIdForClock = matchId
        _matchElapsedSeconds.value = elapsedSeconds
        multiplayerManager.updateLocalMatchElapsedSeconds(elapsedSeconds)
    }

    fun clearGuestPrediction() {
        pendingGuestActions.clear()
        guestAuthoritativeState = null
    }

    fun resetHostAcknowledgements() {
        hostReceipts.clear()
    }

    fun acknowledgedActions() = hostReceipts.latest()

    fun beginHostLaunch() {
        seatsWithRealDeck.clear()
        hostReceipts.clear()
    }

    fun clearGuestSeats() {
        pendingGuestJoinActions.clear()
        seatsWithRealDeck.clear()
    }

    fun removeGuestSeat(seatId: String) {
        pendingGuestJoinActions.remove(seatId)
        seatsWithRealDeck.remove(seatId)
    }

    fun pendingJoin(seatId: String) = pendingGuestJoinActions[seatId]
    fun pendingJoins() = pendingGuestJoinActions.values.toList()
    fun clearPendingJoins() = pendingGuestJoinActions.clear()
    fun markDeckInstalled(seatId: String) = seatsWithRealDeck.add(seatId)

    fun recordSeatIdentity(targetSeatId: String, effectiveCode: String) {
        _activeMatchState.update { current ->
            current?.copy(
                players = current.players.map { p ->
                    if (p.playerId == targetSeatId) p.copy(friendCode = effectiveCode) else p
                }
            )
        }
    }

    fun receiveGuestSnapshot(
        snapshot: MatchState,
        lastAckedClientActionIds: Map<String, String>,
        undoDepth: Int,
        clearPendingActions: Boolean
    ): MatchState {
        clearUndoHistory()
        _canUndo.value = undoDepth > 0
        val matchChanged = lastSyncedMatchIdForClock != snapshot.matchId
        lastSyncedMatchIdForClock = snapshot.matchId
        val resolvedElapsed = if (matchChanged) {
            snapshot.elapsedMatchSeconds
        } else {
            maxOf(_matchElapsedSeconds.value, snapshot.elapsedMatchSeconds)
        }
        _matchElapsedSeconds.value = resolvedElapsed
        multiplayerManager.updateLocalMatchElapsedSeconds(resolvedElapsed)

        val authoritative = snapshot.copy(elapsedMatchSeconds = resolvedElapsed)
        guestAuthoritativeState = authoritative
        if (matchChanged || clearPendingActions) {
            pendingGuestActions.clear()
        } else {
            val myAcked = lastAckedClientActionIds[localSeatPlayerId.value]
            if (pendingGuestActions.acknowledge(myAcked)) resendPendingGuestActions()
        }
        _activeMatchState.value = pendingGuestActions.replay(authoritative)
        return authoritative
    }

    fun receiveUnchangedBoardReceipt(matchId: String, id: String) {
        scope.launch {
            val base = guestAuthoritativeState ?: return@launch
            if (multiplayerRole.value != MultiplayerRole.GUEST || base.matchId != matchId) return@launch
            if (pendingGuestActions.acknowledge(id)) {
                _activeMatchState.value = pendingGuestActions.replay(base)
                resendPendingGuestActions()
            }
        }
    }

    fun receiveAppliedAction(applied: NetworkEnvelope.AppliedAction) {
        scope.launch {
            val base = guestAuthoritativeState ?: _activeMatchState.value
            if (base == null || base.matchId != applied.matchId) {
                multiplayerManager.requestFullSyncFromHost()
                return@launch
            }
            val resolvedElapsed = maxOf(_matchElapsedSeconds.value, applied.elapsedMatchSeconds)
            if (resolvedElapsed > _matchElapsedSeconds.value) {
                _matchElapsedSeconds.value = resolvedElapsed
                multiplayerManager.updateLocalMatchElapsedSeconds(resolvedElapsed)
            }
            val nextAuth = GameReducer.reduce(
                base.copy(elapsedMatchSeconds = resolvedElapsed),
                applied.action
            )
            guestAuthoritativeState = nextAuth
            _canUndo.value = applied.undoDepth > 0
            if (applied.actorPlayerId == localSeatPlayerId.value && applied.clientActionId != null) {
                if (pendingGuestActions.acknowledge(applied.clientActionId)) resendPendingGuestActions()
            }
            _activeMatchState.value = pendingGuestActions.replay(nextAuth)
            val appliedAction = applied.action
            val flushNow = appliedAction is GameAction.ConcedePlayer ||
                (appliedAction is GameAction.AdvancePhase && appliedAction.passTurn)
            scheduleDebouncedSaveMatch(nextAuth, immediate = flushNow)
        }
    }

    fun syncElapsedTime(elapsedSeconds: Long) {
        scope.launch {
            if (elapsedSeconds > _matchElapsedSeconds.value) {
                _matchElapsedSeconds.value = elapsedSeconds
                multiplayerManager.updateLocalMatchElapsedSeconds(elapsedSeconds)
            }
        }
    }

    fun discardSupersededMatch(supersededMatchId: String) {
        scope.launch {
            if (debouncedSaveMatchId == supersededMatchId) {
                debouncedSaveJob?.cancel()
                debouncedSaveJob = null
                debouncedSaveMatchId = null
            }
            persistenceRepository.deleteMatch(supersededMatchId)
            _savedMatches.value = persistenceRepository.listSavedMatches()
        }
    }

    fun updatePresence(isPresent: Boolean) {
        if (!isPresent) {
            val isLeavingLiveTabletop = isTabletopActive() ||
                (multiplayerRole.value != MultiplayerRole.SOLO &&
                    isInMatchRoom())
            if (isLeavingLiveTabletop) {
                val active = if (multiplayerRole.value == MultiplayerRole.GUEST) {
                    guestAuthoritativeState ?: _activeMatchState.value
                } else {
                    _activeMatchState.value
                }
                if (active != null) {
                    scheduleDebouncedSaveMatch(active, immediate = true)
                }
            }
        }
        multiplayerManager.updateLocalTabletopPresence(
            matchId = _activeMatchState.value?.matchId,
            isPresent = isPresent
        )
    }
}
