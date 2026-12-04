package com.omnislate.app.data.network

import com.omnislate.app.data.persistence.FriendsRepository
import com.omnislate.app.data.persistence.SavedMatchSeatSummary
import com.omnislate.app.game.model.MatchState
import com.omnislate.app.game.model.PlayerState

/**
 * Result of mapping the local device to its persistent seat inside a saved P2P [MatchState].
 */
sealed interface LocalSeatResolution {
    data class Resolved(
        val seat: PlayerState,
        val matchedByFriendCode: Boolean
    ) : LocalSeatResolution

    data class Ambiguous(
        val candidateSeats: List<PlayerState>
    ) : LocalSeatResolution
}

/**
 * Planned seat assignment when any player in a 2–4 player pod hosts a resumed match.
 * Original clockwise [MatchState.players] order is strictly preserved.
 */
data class ResumedHostPlan(
    val updatedMatchState: MatchState,
    val hostSeat: PlayerState,
    val guestSeats: List<PlayerState>,
    val clockwiseSeatIds: List<String>
)

/**
 * Result of verifying an incoming Guest peer joining a resumed match room.
 */
sealed interface IncomingGuestSeatResolution {
    data class Assigned(
        val seat: PlayerState,
        val matchedByFriendCode: Boolean
    ) : IncomingGuestSeatResolution

    data class Rejected(
        val reason: String,
        val verification: ResumeSeatVerification = ResumeSeatVerification.IDENTITY_CONFLICT
    ) : IncomingGuestSeatResolution
}

/**
 * Local decision when a user taps "Resume Match" on a saved multiplayer match card.
 */
enum class SmartResumeLocalAction {
    RETURN_TO_LIVE_TABLETOP,
    RETURN_TO_ACTIVE_RESUME_ROOM,
    NEGOTIATE_NEW_SESSION
}

/**
 * Pure, deterministic coordinator for persistent player identity, flexible 2–4 player host-swap,
 * resume handshake verification, stale-save detection, and simultaneous-resume deadlock resolution.
 */
object MatchResumeCoordinator {

    private const val TIMESTAMP_TIE_TOLERANCE_MS = 2_000L

    fun normalizeCode(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return FriendsRepository.normalizeFriendCode(raw)
    }

    /**
     * Resolves which seat inside [matchState] belongs to the local device.
     *
     * Priority:
     * 1. Exact persistent [localFriendCode] match (case-insensitive, normalized).
     * 2. Legacy pre-fix saves lacking `friendCode` on seats: unique case-insensitive [localDisplayName] match
     *    among seats without a conflicting `friendCode`.
     * 3. Otherwise returns [LocalSeatResolution.Ambiguous] so the UI can ask the user to confirm
     *    their seat rather than silently assigning `players[0]`.
     */
    fun resolveLocalSeatForSavedMatch(
        matchState: MatchState,
        localFriendCode: String?,
        localDisplayName: String?
    ): LocalSeatResolution {
        val players = matchState.players
        if (players.isEmpty()) return LocalSeatResolution.Ambiguous(emptyList())

        val normalizedLocalCode = normalizeCode(localFriendCode)
        if (normalizedLocalCode.isNotEmpty()) {
            val byCode = players.firstOrNull { normalizeCode(it.friendCode) == normalizedLocalCode }
            if (byCode != null) {
                return LocalSeatResolution.Resolved(seat = byCode, matchedByFriendCode = true)
            }
        }

        // Legacy fallback: only consider seats that have NO friendCode recorded yet
        val uncodedSeats = players.filter { normalizeCode(it.friendCode).isEmpty() }
        val cleanName = localDisplayName?.trim().orEmpty()
        if (cleanName.isNotEmpty() && uncodedSeats.isNotEmpty()) {
            val nameMatches = uncodedSeats.filter { it.name.trim().equals(cleanName, ignoreCase = true) }
            if (nameMatches.size == 1) {
                return LocalSeatResolution.Resolved(seat = nameMatches.first(), matchedByFriendCode = false)
            }
        }

        // If exactly one seat has no friendCode while all other seats have different friendCodes,
        // that remaining uncoded seat belongs to this device.
        if (normalizedLocalCode.isNotEmpty() && uncodedSeats.size == 1) {
            return LocalSeatResolution.Resolved(seat = uncodedSeats.first(), matchedByFriendCode = false)
        }

        return LocalSeatResolution.Ambiguous(candidateSeats = players)
    }

    /**
     * Lightweight seat lookup for [SavedMatchSeatSummary] cards in the Saved Matches list.
     */
    fun resolveLocalSeatIdForSummary(
        seats: List<SavedMatchSeatSummary>,
        localFriendCode: String?,
        localDisplayName: String?
    ): String? {
        if (seats.isEmpty()) return null
        val normalizedLocalCode = normalizeCode(localFriendCode)
        if (normalizedLocalCode.isNotEmpty()) {
            seats.firstOrNull { normalizeCode(it.friendCode) == normalizedLocalCode }?.let { return it.playerId }
        }
        val uncoded = seats.filter { normalizeCode(it.friendCode).isEmpty() }
        val cleanName = localDisplayName?.trim().orEmpty()
        if (cleanName.isNotEmpty() && uncoded.isNotEmpty()) {
            val matches = uncoded.filter { it.name.trim().equals(cleanName, ignoreCase = true) }
            if (matches.size == 1) return matches.first().playerId
        }
        if (normalizedLocalCode.isNotEmpty() && uncoded.size == 1) {
            return uncoded.first().playerId
        }
        return null
    }

    /**
     * Builds the host-swap plan when the player in [hostSeatPlayerId] hosts a resumed match.
     * - Preserves the exact original clockwise [MatchState.players] list order.
     * - Stamps [MatchState.hostPlayerId] = [hostSeatPlayerId].
     * - Backfills [localFriendCode] onto the host's [PlayerState] if upgrading a legacy save.
     */
    fun buildResumedHostSeatPlan(
        matchState: MatchState,
        hostSeatPlayerId: String,
        localFriendCode: String?,
        localDisplayName: String? = null
    ): ResumedHostPlan? {
        val hostSeat = matchState.playerById(hostSeatPlayerId) ?: return null
        val normalizedLocalCode = normalizeCode(localFriendCode).takeIf { it.isNotEmpty() }
        val cleanDisplay = localDisplayName?.trim()?.takeIf { it.isNotEmpty() }

        val updatedPlayers = matchState.players.map { player ->
            if (player.playerId == hostSeatPlayerId) {
                player.copy(
                    friendCode = player.friendCode?.takeIf { normalizeCode(it).isNotEmpty() } ?: normalizedLocalCode,
                    name = cleanDisplay ?: player.name
                )
            } else {
                player
            }
        }
        val updatedMatch = matchState.copy(
            players = updatedPlayers,
            hostPlayerId = hostSeatPlayerId,
            isMultiplayerMatch = true
        )
        val updatedHostSeat = updatedMatch.playerById(hostSeatPlayerId) ?: hostSeat
        val guestSeats = updatedMatch.players.filter { it.playerId != hostSeatPlayerId }
        return ResumedHostPlan(
            updatedMatchState = updatedMatch,
            hostSeat = updatedHostSeat,
            guestSeats = guestSeats,
            clockwiseSeatIds = updatedMatch.players.map { it.playerId }
        )
    }

    /**
     * Validates an incoming Guest peer joining a resumed match room and resolves their exact saved seat.
     * Rejects duplicate identities (claiming the Host's identity or another connected peer's seat)
     * and prevents unknown peers from hijacking another player's saved seat.
     */
    fun resolveIncomingGuestSeat(
        matchState: MatchState,
        hostSeatPlayerId: String,
        hostFriendCode: String?,
        guestFriendCode: String?,
        guestDisplayName: String?,
        claimedSeatId: String?,
        assignedFriendCodesBySeat: Map<String, String>
    ): IncomingGuestSeatResolution {
        val normHostCode = normalizeCode(hostFriendCode)
        val normGuestCode = normalizeCode(guestFriendCode)

        if (normHostCode.isNotEmpty() && normGuestCode.isNotEmpty() && normHostCode == normGuestCode) {
            return IncomingGuestSeatResolution.Rejected(
                reason = "Duplicate identity: peer has the same friend code as the Host ($normGuestCode)."
            )
        }

        val guestSeats = matchState.players.filter { it.playerId != hostSeatPlayerId }
        if (guestSeats.isEmpty()) {
            return IncomingGuestSeatResolution.Rejected(
                reason = "This saved match has no open guest seats."
            )
        }

        // 1. Strict persistent friendCode match
        if (normGuestCode.isNotEmpty()) {
            // Ensure this friendCode isn't already bound to a different seat
            val hostSeatCode = normalizeCode(matchState.playerById(hostSeatPlayerId)?.friendCode)
            if (hostSeatCode.isNotEmpty() && hostSeatCode == normGuestCode) {
                return IncomingGuestSeatResolution.Rejected(
                    reason = "Seat conflict: friend code $normGuestCode belongs to the Host seat."
                )
            }

            val exactSeat = guestSeats.firstOrNull { normalizeCode(it.friendCode) == normGuestCode }
            if (exactSeat != null) {
                val existingOccupantCode = normalizeCode(assignedFriendCodesBySeat[exactSeat.playerId])
                if (existingOccupantCode.isNotEmpty() && existingOccupantCode != normGuestCode) {
                    return IncomingGuestSeatResolution.Rejected(
                        reason = "Seat ${exactSeat.name} is already occupied by another player ($existingOccupantCode)."
                    )
                }
                return IncomingGuestSeatResolution.Assigned(seat = exactSeat, matchedByFriendCode = true)
            }
        }

        // 2. Legacy save fallback: only match seats without a recorded friendCode
        val uncodedGuestSeats = guestSeats.filter { seat ->
            normalizeCode(seat.friendCode).isEmpty() &&
                (normalizeCode(assignedFriendCodesBySeat[seat.playerId]).isEmpty() ||
                    (normGuestCode.isNotEmpty() &&
                        normalizeCode(assignedFriendCodesBySeat[seat.playerId]) == normGuestCode))
        }

        if (uncodedGuestSeats.isEmpty()) {
            return IncomingGuestSeatResolution.Rejected(
                reason = if (normGuestCode.isNotEmpty()) {
                    "Player $normGuestCode is not part of saved match #${matchState.matchId}."
                } else {
                    "Unable to verify player identity for saved match #${matchState.matchId}."
                }
            )
        }

        val cleanName = guestDisplayName?.trim().orEmpty()
        if (cleanName.isNotEmpty()) {
            val byName = uncodedGuestSeats.filter { it.name.trim().equals(cleanName, ignoreCase = true) }
            if (byName.size == 1) {
                return IncomingGuestSeatResolution.Assigned(seat = byName.first(), matchedByFriendCode = false)
            }
        }

        if (!claimedSeatId.isNullOrBlank() && claimedSeatId != hostSeatPlayerId) {
            val byClaim = uncodedGuestSeats.firstOrNull { it.playerId == claimedSeatId }
            if (byClaim != null) {
                return IncomingGuestSeatResolution.Assigned(seat = byClaim, matchedByFriendCode = false)
            }
        }

        if (uncodedGuestSeats.size == 1) {
            return IncomingGuestSeatResolution.Assigned(seat = uncodedGuestSeats.first(), matchedByFriendCode = false)
        }

        return IncomingGuestSeatResolution.Rejected(
            reason = "Could not unambiguously match ${cleanName.ifEmpty { normGuestCode.ifEmpty { "guest" } }} to a saved seat."
        )
    }

    /**
     * Resolves a Guest device's own seat ID when receiving an authoritative [MatchState] snapshot.
     * Supports host-swap: `"player_1"` is a completely valid Guest seat whenever another player is Host!
     */
    fun resolveGuestSeatFromMatchSnapshot(
        matchState: MatchState,
        localFriendCode: String?,
        currentSeatId: String?,
        localDisplayName: String? = null
    ): String {
        val hostSeatId = matchState.effectiveHostPlayerId()
        val nonHostPlayers = matchState.players.filter { it.playerId != hostSeatId }
        val nonHostIds = nonHostPlayers.map { it.playerId }

        val normLocalCode = normalizeCode(localFriendCode)
        if (normLocalCode.isNotEmpty()) {
            nonHostPlayers.firstOrNull { normalizeCode(it.friendCode) == normLocalCode }
                ?.let { return it.playerId }
        }

        val cleanName = localDisplayName?.trim().orEmpty()
        if (cleanName.isNotEmpty()) {
            val byName = nonHostPlayers.filter {
                normalizeCode(it.friendCode).isEmpty() && it.name.trim().equals(cleanName, ignoreCase = true)
            }
            if (byName.size == 1) return byName.first().playerId
        }

        if (!currentSeatId.isNullOrBlank() && currentSeatId != hostSeatId && currentSeatId in nonHostIds) {
            return currentSeatId
        }
        return nonHostIds.firstOrNull()
            ?: matchState.players.firstOrNull { it.playerId != hostSeatId }?.playerId
            ?: "opponent_1"
    }

    /**
     * Resolves a Guest device's own seat ID when receiving a [LobbyRoomState] snapshot.
     * Supports host-swap: `"player_1"` is matched cleanly when the original Host joins as Guest!
     */
    fun resolveGuestSeatFromRoomSnapshot(
        roomState: LobbyRoomState,
        localFriendCode: String?,
        currentSeatId: String?,
        localDisplayName: String? = null
    ): String {
        val hostSeatId = roomState.effectiveHostSeatId()
        val nonHostSeats = roomState.seats.filter { !it.isHost && it.seatPlayerId != hostSeatId }
        val nonHostIds = nonHostSeats.map { it.seatPlayerId }

        val normLocalCode = normalizeCode(localFriendCode)
        if (normLocalCode.isNotEmpty()) {
            nonHostSeats.firstOrNull { normalizeCode(it.friendCode) == normLocalCode }
                ?.let { return it.seatPlayerId }
        }

        val cleanName = localDisplayName?.trim().orEmpty()
        if (cleanName.isNotEmpty()) {
            val byName = nonHostSeats.filter {
                normalizeCode(it.friendCode).isEmpty() &&
                    it.displayName.trim().equals(cleanName, ignoreCase = true)
            }
            if (byName.size == 1) return byName.first().seatPlayerId
        }

        if (!currentSeatId.isNullOrBlank() && currentSeatId != hostSeatId && currentSeatId in nonHostIds) {
            return currentSeatId
        }
        return nonHostIds.firstOrNull() ?: "opponent_1"
    }

    /**
     * Compares save freshness between two copies of the same match.
     * Returns positive if A is newer, negative if B is newer, 0 if equivalent.
     * Priority: `stateVersion` (when both > 0) -> `turnNumber` -> `lastUpdatedTimestamp` (> 2s diff).
     */
    fun compareSaveFreshness(
        versionA: Long,
        turnA: Int,
        timestampA: Long,
        versionB: Long,
        turnB: Int,
        timestampB: Long
    ): Int {
        if (versionA > 0L || versionB > 0L) {
            if (versionA != versionB) return versionA.compareTo(versionB)
        }
        if (turnA != turnB) return turnA.compareTo(turnB)
        val tsDiff = timestampA - timestampB
        if (tsDiff > TIMESTAMP_TIE_TOLERANCE_MS) return 1
        if (tsDiff < -TIMESTAMP_TIE_TOLERANCE_MS) return -1
        return 0
    }

    /**
     * Evaluates a joining Guest's reported local saved match against the Host's resumed match.
     */
    fun evaluateResumeHandshake(
        hostMatchId: String,
        hostVersion: Long,
        hostTurn: Int,
        hostTimestamp: Long,
        guestMatchId: String?,
        guestVersion: Long?,
        guestTurn: Int?,
        guestTimestamp: Long?
    ): ResumeSeatVerification {
        if (guestMatchId.isNullOrBlank()) {
            // Guest has no local copy (or joined directly from an invite) — will adopt Host's snapshot cleanly
            return ResumeSeatVerification.HOST_NEWER
        }
        if (guestMatchId != hostMatchId) {
            return ResumeSeatVerification.MATCH_MISMATCH
        }
        val gVersion = guestVersion ?: 0L
        val gTurn = guestTurn ?: hostTurn
        val gTs = guestTimestamp ?: hostTimestamp
        val cmp = compareSaveFreshness(
            versionA = hostVersion,
            turnA = hostTurn,
            timestampA = hostTimestamp,
            versionB = gVersion,
            turnB = gTurn,
            timestampB = gTs
        )
        return when {
            cmp == 0 -> ResumeSeatVerification.VERIFIED
            cmp > 0 -> ResumeSeatVerification.HOST_NEWER
            else -> ResumeSeatVerification.GUEST_NEWER
        }
    }

    /**
     * Deterministic conflict-free tie-breaker when two peers simultaneously tap "Resume Match"
     * for the exact same `matchId`, or when a cold-starting peer collides with an already-live Host.
     *
     * Returns `true` if the local device should automatically yield Host and join [peerFriendCode]
     * as Guest:
     * 1. A Host already live `IN_MATCH` on the tabletop ALWAYS keeps Host over a `PRE_MATCH` Resume Room.
     * 2. Peer has a strictly fresher save (higher `stateVersion`, `turnNumber`, or newer timestamp).
     * 3. Saves are equally fresh AND local normalized `friendCode` > peer's normalized `friendCode`
     *    (smaller code stays Host, larger code becomes Guest — transitive across 2–4 players!).
     */
    fun shouldYieldSimultaneousResumeHost(
        localFriendCode: String,
        localVersion: Long,
        localTurn: Int,
        localTimestamp: Long,
        peerFriendCode: String,
        peerVersion: Long,
        peerTurn: Int,
        peerTimestamp: Long,
        localIsLiveInMatch: Boolean = false,
        peerIsLiveInMatch: Boolean = false
    ): Boolean {
        val normLocal = normalizeCode(localFriendCode)
        val normPeer = normalizeCode(peerFriendCode)
        if (normLocal.isEmpty() || normPeer.isEmpty() || normLocal == normPeer) return false

        if (peerIsLiveInMatch && !localIsLiveInMatch) return true
        if (localIsLiveInMatch && !peerIsLiveInMatch) return false

        val freshnessCmp = compareSaveFreshness(
            versionA = localVersion,
            turnA = localTurn,
            timestampA = localTimestamp,
            versionB = peerVersion,
            turnB = peerTurn,
            timestampB = peerTimestamp
        )
        return when {
            freshnessCmp < 0 -> true  // Peer has newer save -> yield Host so newest state wins!
            freshnessCmp > 0 -> false // Local has newer save -> keep Host!
            else -> normLocal > normPeer
        }
    }

    /**
     * One-tap "Smart Resume" decision when a user taps "Resume Match" and sees an online peer
     * already hosting that exact `matchId`.
     *
     * Returns `true` to join the peer immediately as Guest:
     * - Always `true` when the peer is already live `IN_MATCH` on the tabletop.
     * - `true` when the peer's Resume Room save is equal or newer than our local copy.
     * Returns `false` (open as Host so the peer auto-yields) only when the peer is still in
     * `PRE_MATCH` AND our local save is strictly newer.
     */
    fun shouldJoinPeerOnSmartResume(
        localVersion: Long,
        localTurn: Int,
        localTimestamp: Long,
        peerVersion: Long,
        peerTurn: Int,
        peerTimestamp: Long,
        peerIsLiveInMatch: Boolean
    ): Boolean {
        if (peerIsLiveInMatch) return true
        return compareSaveFreshness(
            versionA = localVersion,
            turnA = localTurn,
            timestampA = localTimestamp,
            versionB = peerVersion,
            turnB = peerTurn,
            timestampB = peerTimestamp
        ) <= 0
    }

    /**
     * Returns `true` when the Host must keep its room and seat identities alive even if all
     * Guests temporarily disconnect or leave (e.g., mid-match or inside a Resume Room).
     */
    fun shouldPreserveHostRoomOnGuestDisconnect(
        roomPhase: RoomPhase?,
        isResumingMatch: Boolean
    ): Boolean {
        return isResumingMatch || roomPhase == RoomPhase.IN_MATCH
    }

    /**
     * Returns `true` when launching from a Host Game Room must reuse/re-sync [activeMatch]
     * under its existing `matchId` rather than minting a brand-new `matchId` (which would
     * create duplicate saved matches for the same game).
     */
    fun shouldContinueExistingMatchOnLaunch(
        roomPhase: RoomPhase?,
        isResumingMatch: Boolean,
        activeMatch: MatchState?
    ): Boolean {
        if (activeMatch == null || !activeMatch.isMultiplayerMatch) return false
        return isResumingMatch || roomPhase == RoomPhase.IN_MATCH
    }

    /**
     * Determines whether tapping "Resume Match" for [requestedMatchId] should immediately reuse
     * the already-live local session rather than disconnecting or re-negotiating a new room.
     */
    fun resolveSmartResumeLocalAction(
        requestedMatchId: String,
        role: MultiplayerRole,
        roomPhase: RoomPhase?,
        activeMatchId: String?,
        isResumingMatch: Boolean,
        guestStatus: PeerSeatStatus
    ): SmartResumeLocalAction {
        if (requestedMatchId.isBlank() || activeMatchId != requestedMatchId) {
            return SmartResumeLocalAction.NEGOTIATE_NEW_SESSION
        }
        if (roomPhase == RoomPhase.IN_MATCH) {
            if (role == MultiplayerRole.HOST) {
                return SmartResumeLocalAction.RETURN_TO_LIVE_TABLETOP
            }
            if (role == MultiplayerRole.GUEST && guestStatus == PeerSeatStatus.CONNECTED) {
                return SmartResumeLocalAction.RETURN_TO_LIVE_TABLETOP
            }
        }
        if (role == MultiplayerRole.HOST && isResumingMatch && roomPhase == RoomPhase.PRE_MATCH) {
            return SmartResumeLocalAction.RETURN_TO_ACTIVE_RESUME_ROOM
        }
        return SmartResumeLocalAction.NEGOTIATE_NEW_SESSION
    }
}
