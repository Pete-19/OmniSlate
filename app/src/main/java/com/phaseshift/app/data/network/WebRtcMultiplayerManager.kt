package com.phaseshift.app.data.network

import android.content.Context
import com.phaseshift.app.data.persistence.FriendsRepository
import com.phaseshift.app.data.persistence.SavedFriend
import com.phaseshift.app.game.model.GameAction
import com.phaseshift.app.game.model.MatchState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer
import java.util.Collections
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class MultiplayerRole {
    SOLO,
    HOST,
    GUEST
}

enum class PeerSeatStatus(val label: String) {
    IDLE("Ready to Invite Friend"),
    GATHERING_ICE("Connecting to Friend..."),
    OFFER_READY("Waiting for Friend to Accept..."),
    CONNECTING("Completing Handshake..."),
    CONNECTED("Connected (Live Ready)"),
    DISCONNECTED("Disconnected"),
    ERROR("Connection Error")
}

enum class PeerTransportType(val label: String) {
    NONE("Not Connected"),
    WEBRTC("WebRTC Direct"),
    LAN("Wi-Fi Direct"),
    RELAY("Internet Relay")
}

data class PeerSeatState(
    val seatPlayerId: String,
    val seatName: String,
    val friendCode: String? = null,
    val status: PeerSeatStatus = PeerSeatStatus.IDLE,
    val transportType: PeerTransportType = PeerTransportType.NONE,
    val offerCode: String? = null,
    val errorMessage: String? = null
)

data class FriendOnlineStatus(
    val friendCode: String,
    val displayName: String,
    val isOnline: Boolean = false,
    val isSameWifiLan: Boolean = false,
    val lanIp: String? = null,
    val lanTcpPort: Int? = null,
    val lastSeenMs: Long = 0L
)

@Serializable
data class IncomingMatchInvite(
    val inviteId: String,
    val hostFriendCode: String,
    val hostDisplayName: String,
    val roomId: String,
    val assignedSeatPlayerId: String,
    val offerCode: String? = null,
    val hostLanIp: String? = null,
    val hostLanPort: Int? = null
)

@Serializable
private data class FriendSignalPacket(
    val packetId: String,
    val type: String, // "HELLO", "HELLO_ACK", "INVITE", "AUTO_OFFER", "AUTO_ANSWER", "ICE_CANDIDATE", "ENVELOPE", "CHUNK"
    val senderCode: String,
    val senderName: String,
    val targetCode: String = "",
    val seatPlayerId: String? = null,
    val roomId: String? = null,
    val signalingCode: String? = null,
    val iceCandidate: IceCandidateDto? = null,
    val envelopeBase64: String? = null,
    val lanIp: String? = null,
    val lanPort: Int? = null,
    val chunkGroupId: String? = null,
    val chunkIndex: Int = 0,
    val totalChunks: Int = 1,
    val chunkData: String? = null
)

class WebRtcMultiplayerManager(
    context: Context,
    private val onFriendDiscoveredOrUpdated: (friendCode: String, displayName: String, lanIp: String?) -> Unit,
    private val onFriendRequestReceived: (friendCode: String, displayName: String, lanIp: String?) -> Unit = { _, _, _ -> },
    private val onFriendRequestAccepted: (friendCode: String, displayName: String, lanIp: String?) -> Unit = { _, _, _ -> },
    private val onFriendRequestDenied: (friendCode: String) -> Unit = {},
    private val onHostReceivedActionRequest: (senderPlayerId: String, action: GameAction, clientActionId: String?) -> Unit,
    private val onHostReceivedGuestRoomUpdate: (senderPlayerId: String, update: NetworkEnvelope.GuestRoomUpdate) -> Unit = { _, _ -> },
    private val onHostPeerConnected: (seatPlayerId: String) -> Unit,
    private val onGuestReceivedStateSnapshot: (MatchState, Map<String, String>) -> Unit,
    private val onGuestReceivedAppliedAction: (NetworkEnvelope.AppliedAction) -> Unit = {},
    private val onGuestReceivedRoomSnapshot: (roomState: LobbyRoomState, returnToRoomScreen: Boolean, roomClosed: Boolean) -> Unit = { _, _, _ -> },
    private val onGuestConnectedToHost: (assignedSeatPlayerId: String) -> Unit,
    private val onPeerElapsedTimeSynced: (elapsedSeconds: Long) -> Unit = {}
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val signalJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val okHttpClient = OkHttpClient.Builder()
        .pingInterval(15, TimeUnit.SECONDS)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private val _localFriendCode = MutableStateFlow("")
    val localFriendCode: StateFlow<String> = _localFriendCode.asStateFlow()

    private val _localDisplayName = MutableStateFlow("Player 1")

    private val _role = MutableStateFlow(MultiplayerRole.SOLO)
    val role: StateFlow<MultiplayerRole> = _role.asStateFlow()

    private val _localSeatPlayerId = MutableStateFlow("player_1")
    val localSeatPlayerId: StateFlow<String> = _localSeatPlayerId.asStateFlow()

    private val _hostSeats = MutableStateFlow<List<PeerSeatState>>(
        listOf(
            PeerSeatState(
                seatPlayerId = "opponent_1",
                seatName = "Seat 2 (Friend 1)"
            )
        )
    )
    val hostSeats: StateFlow<List<PeerSeatState>> = _hostSeats.asStateFlow()

    private val _guestStatus = MutableStateFlow(PeerSeatStatus.IDLE)
    val guestStatus: StateFlow<PeerSeatStatus> = _guestStatus.asStateFlow()

    private val _guestAnswerCode = MutableStateFlow<String?>(null)
    val guestAnswerCode: StateFlow<String?> = _guestAnswerCode.asStateFlow()

    private val _guestError = MutableStateFlow<String?>(null)
    val guestError: StateFlow<String?> = _guestError.asStateFlow()

    private val _onlineFriends = MutableStateFlow<Map<String, FriendOnlineStatus>>(emptyMap())
    val onlineFriends: StateFlow<Map<String, FriendOnlineStatus>> = _onlineFriends.asStateFlow()

    private val _incomingInvite = MutableStateFlow<IncomingMatchInvite?>(null)
    val incomingInvite: StateFlow<IncomingMatchInvite?> = _incomingInvite.asStateFlow()

    private var peerConnectionFactory: PeerConnectionFactory? = null

    private val hostPeerConnections = ConcurrentHashMap<String, PeerConnection>()
    private val hostDataChannels = ConcurrentHashMap<String, DataChannel>()
    private val hostChunkReassemblers = ConcurrentHashMap<String, DataChannelChunkCodec.Reassembler>()
    private val seatToFriendCode = ConcurrentHashMap<String, String>()

    private var guestPeerConnection: PeerConnection? = null
    private var guestDataChannel: DataChannel? = null
    private val guestChunkReassembler = DataChannelChunkCodec.Reassembler()
    private var connectedHostFriendCode: String? = null

    // Inbox WebSocket + Room WebSocket + Unified Bi-Directional LAN TCP sockets
    private var inboxWebSocket: WebSocket? = null
    private var activeRoomId: String? = null
    private var roomWebSocket: WebSocket? = null

    private var lanServerSocket: ServerSocket? = null
    private var lanServerPort: Int = 0
    private val activeLanWriters = ConcurrentHashMap<String, PrintWriter>()
    private var lanDiscoveryJob: Job? = null

    private val processedPacketIds = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
    private val processedEnvelopeIds = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
    private val incomingChunkBuffer = ConcurrentHashMap<String, ConcurrentHashMap<Int, String>>()
    private val guestJoinedMatchIds = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())

    // LAN socketKey -> peer friend code (so we know which peers already have a direct link)
    private val lanWriterFriendCodes = ConcurrentHashMap<String, String>()
    private val lanWriterSeatIds = ConcurrentHashMap<String, String>()

    // Host authority bookkeeping (strictly contiguous per matchId for AppliedAction delta sync)
    @Volatile private var hostLaunchedMatchId: String? = null
    private var hostSnapshotSeq: Long = 0L
    private var hostRoomSnapshotSeq: Long = 0L

    // Guest ordering bookkeeping (drop stale / out-of-order snapshots and detect delta gaps)
    @Volatile private var guestLastMatchId: String? = null
    @Volatile private var guestLastSeq: Long = 0L
    @Volatile private var lastGuestGapSyncMs: Long = 0L

    // Live Tabletop Presence tracking (locks board & library when any active player leaves or disconnects)
    @Volatile private var localAtTabletop: Boolean = false
    @Volatile private var localTabletopMatchId: String? = null
    @Volatile private var localMatchElapsedSeconds: Long = 0L
    private val remotePresentGuestSeats = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
    private val guestPresenceLeaseMs = ConcurrentHashMap<String, Long>()
    @Volatile private var hostPresenceLeaseMs: Long = 0L
    @Volatile private var lastGuestAutoSyncReqMs: Long = 0L
    private var presenceWatchdogJob: Job? = null
    private val _presentTabletopPlayerIds = MutableStateFlow<Set<String>>(emptySet())
    val presentTabletopPlayerIds: StateFlow<Set<String>> = _presentTabletopPlayerIds.asStateFlow()

    // Conflated internet-relay (ntfy.sh) fallback for snapshots: only the newest state is relayed
    private val relayLock = Any()
    private var pendingRelayPacket: FriendSignalPacket? = null
    private var relayJob: Job? = null

    private val _transportLabel = MutableStateFlow("Offline")
    /** Human-readable description of the live link to peers ("WebRTC direct", "Wi-Fi direct", "Internet relay"). */
    val transportLabel: StateFlow<String> = _transportLabel.asStateFlow()

    private val iceServers: List<PeerConnection.IceServer> by lazy {
        listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:openrelay.metered.ca:80").createIceServer(),
            PeerConnection.IceServer.builder("turn:openrelay.metered.ca:80")
                .setUsername("openrelayproject")
                .setPassword("openrelayproject")
                .createIceServer(),
            PeerConnection.IceServer.builder("turn:openrelay.metered.ca:443")
                .setUsername("openrelayproject")
                .setPassword("openrelayproject")
                .createIceServer(),
            PeerConnection.IceServer.builder("turn:openrelay.metered.ca:443?transport=tcp")
                .setUsername("openrelayproject")
                .setPassword("openrelayproject")
                .createIceServer()
        )
    }

    @Synchronized
    private fun ensureFactory(): PeerConnectionFactory {
        peerConnectionFactory?.let { return it }
        val initOptions = PeerConnectionFactory.InitializationOptions
            .builder(appContext)
            .setEnableInternalTracer(false)
            .createInitializationOptions()
        PeerConnectionFactory.initialize(initOptions)
        return PeerConnectionFactory.builder()
            .createPeerConnectionFactory()
            .also { peerConnectionFactory = it }
    }

    fun initializeFriendIdentity(friendCode: String, displayName: String, savedFriends: List<SavedFriend>) {
        val cleanCode = FriendsRepository.normalizeFriendCode(friendCode)
        _localDisplayName.value = displayName.trim().ifEmpty { "Player" }
        val codeChanged = _localFriendCode.value != cleanCode
        _localFriendCode.value = cleanCode

        if (codeChanged || inboxWebSocket == null) {
            startInboxSubscription(cleanCode)
        }
        startLanServicesIfNeeded()
        startPresenceHeartbeatWatchdogIfNeeded()
        pingSavedFriends(savedFriends)
    }

    fun updateLocalMatchElapsedSeconds(seconds: Long) {
        localMatchElapsedSeconds = seconds
    }

    fun updateLocalDisplayName(newName: String, savedFriends: List<SavedFriend>) {
        _localDisplayName.value = newName.trim().ifEmpty { "Player" }
        pingSavedFriends(savedFriends)
    }

    fun pingSavedFriends(savedFriends: List<SavedFriend>) {
        val myCode = _localFriendCode.value
        if (myCode.isEmpty()) return
        val myIp = getLocalIpv4Address()
        scope.launch {
            sendLanPresenceBroadcast()
            for (friend in savedFriends) {
                val targetCode = FriendsRepository.normalizeFriendCode(friend.friendCode)
                if (targetCode.isNotEmpty() && !targetCode.equals(myCode, ignoreCase = true)) {
                    sendSignalPacketToFriend(
                        targetFriendCode = targetCode,
                        packet = FriendSignalPacket(
                            packetId = UUID.randomUUID().toString(),
                            type = "HELLO",
                            senderCode = myCode,
                            senderName = _localDisplayName.value,
                            targetCode = targetCode,
                            lanIp = myIp,
                            lanPort = lanServerPort.takeIf { it > 0 }
                        )
                    )
                }
            }
        }
    }

    fun sendFriendRequestAndPing(friendCode: String) {
        val targetCode = FriendsRepository.normalizeFriendCode(friendCode)
        val myCode = _localFriendCode.value
        if (targetCode.length < 4 || myCode.isEmpty() || targetCode.equals(myCode, ignoreCase = true)) return
        scope.launch {
            sendSignalPacketToFriend(
                targetFriendCode = targetCode,
                packet = FriendSignalPacket(
                    packetId = UUID.randomUUID().toString(),
                    type = "FRIEND_REQUEST",
                    senderCode = myCode,
                    senderName = _localDisplayName.value,
                    targetCode = targetCode,
                    lanIp = getLocalIpv4Address(),
                    lanPort = lanServerPort.takeIf { it > 0 }
                )
            )
        }
    }

    fun sendFriendAccept(friendCode: String) {
        val targetCode = FriendsRepository.normalizeFriendCode(friendCode)
        val myCode = _localFriendCode.value
        if (targetCode.length < 4 || myCode.isEmpty() || targetCode.equals(myCode, ignoreCase = true)) return
        scope.launch {
            sendSignalPacketToFriend(
                targetFriendCode = targetCode,
                packet = FriendSignalPacket(
                    packetId = UUID.randomUUID().toString(),
                    type = "FRIEND_ACCEPT",
                    senderCode = myCode,
                    senderName = _localDisplayName.value,
                    targetCode = targetCode,
                    lanIp = getLocalIpv4Address(),
                    lanPort = lanServerPort.takeIf { it > 0 }
                )
            )
        }
    }

    fun sendFriendDeny(friendCode: String) {
        val targetCode = FriendsRepository.normalizeFriendCode(friendCode)
        val myCode = _localFriendCode.value
        if (targetCode.length < 4 || myCode.isEmpty() || targetCode.equals(myCode, ignoreCase = true)) return
        scope.launch {
            sendSignalPacketToFriend(
                targetFriendCode = targetCode,
                packet = FriendSignalPacket(
                    packetId = UUID.randomUUID().toString(),
                    type = "FRIEND_DENY",
                    senderCode = myCode,
                    senderName = _localDisplayName.value,
                    targetCode = targetCode
                )
            )
        }
    }

    /**
     * 1-Tap Instant Friend Invite & Connect!
     * Uses one stable Host room ID so up to 3 guests (4 players total) share the same room.
     */
    fun inviteAndConnectFriend(friendCode: String, friendName: String, matchId: String? = null) {
        val cleanFriendCode = FriendsRepository.normalizeFriendCode(friendCode)
        if (cleanFriendCode.isEmpty()) return

        _role.value = MultiplayerRole.HOST
        _localSeatPlayerId.value = "player_1"

        val existingSeat = _hostSeats.value.firstOrNull {
            it.friendCode.equals(cleanFriendCode, ignoreCase = true)
        } ?: _hostSeats.value.firstOrNull {
            it.status == PeerSeatStatus.IDLE && it.friendCode == null
        }

        val targetSeatId = if (existingSeat != null) {
            existingSeat.seatPlayerId
        } else {
            val added = addGuestSeat() ?: return
            added.seatPlayerId
        }

        seatToFriendCode[targetSeatId] = cleanFriendCode

        updateHostSeat(targetSeatId) {
            it.copy(
                seatName = "$friendName ($cleanFriendCode)",
                friendCode = cleanFriendCode,
                status = PeerSeatStatus.GATHERING_ICE,
                errorMessage = null
            )
        }

        // Reuse the Host's active stable room so inviting Guest #2 / #3 never drops Guest #1!
        val roomId = matchId
            ?: activeRoomId
            ?: "room_${_localFriendCode.value.ifEmpty { "host" }}_${UUID.randomUUID().toString().take(6)}"
        joinSharedRoomWebSocket(roomId)

        // Open direct LAN TCP socket if friend's LAN IP is known
        val friendOnline = _onlineFriends.value[cleanFriendCode]
        if (friendOnline?.lanIp != null && (friendOnline.lanTcpPort ?: 0) > 0) {
            connectLanSocketToPeer(
                ip = friendOnline.lanIp,
                port = friendOnline.lanTcpPort!!,
                peerFriendCode = cleanFriendCode,
                seatPlayerId = targetSeatId,
                asHost = true
            )
        }

        generateHostOfferForSeat(
            seatPlayerId = targetSeatId,
            matchId = roomId,
            autoSendToFriendCode = cleanFriendCode
        )
    }

    /**
     * Called when the Guest taps "Accept & Join Match" on an incoming Friend Match Invite.
     */
    fun acceptIncomingFriendInvite(invite: IncomingMatchInvite) {
        _incomingInvite.value = null
        _role.value = MultiplayerRole.GUEST
        _localSeatPlayerId.value = invite.assignedSeatPlayerId
        connectedHostFriendCode = invite.hostFriendCode
        _guestStatus.value = PeerSeatStatus.CONNECTING
        _guestError.value = null

        joinSharedRoomWebSocket(invite.roomId)

        // 1. If Host provided a LAN IP on the same Wi-Fi, connect via direct TCP socket (<50ms)!
        if (!invite.hostLanIp.isNullOrBlank() && (invite.hostLanPort ?: 0) > 0) {
            connectLanSocketToPeer(
                ip = invite.hostLanIp,
                port = invite.hostLanPort!!,
                peerFriendCode = invite.hostFriendCode,
                seatPlayerId = invite.assignedSeatPlayerId,
                asHost = false
            )
        }

        // 2. Immediately send AUTO_ANSWER back to the Host so the Host's seat turns Connected right away,
        // even before WebRTC finishes ICE gathering!
        sendSignalPacketToFriend(
            targetFriendCode = invite.hostFriendCode,
            packet = FriendSignalPacket(
                packetId = UUID.randomUUID().toString(),
                type = "AUTO_ANSWER",
                senderCode = _localFriendCode.value,
                senderName = _localDisplayName.value,
                targetCode = invite.hostFriendCode,
                seatPlayerId = invite.assignedSeatPlayerId,
                roomId = invite.roomId,
                signalingCode = null
            )
        )

        // 3. Also complete WebRTC Offer/Answer in the background if Offer code is present
        if (!invite.offerCode.isNullOrBlank()) {
            acceptHostOfferAndGenerateAnswer(
                rawOfferCode = invite.offerCode,
                autoSendAnswerToHostCode = invite.hostFriendCode,
                roomId = invite.roomId
            )
        }

        // 4. Mark Guest connected and immediately send Guest's deck (`JoinSeat`) to the Host!
        _guestStatus.value = PeerSeatStatus.CONNECTED
        onGuestConnectedToHost(invite.assignedSeatPlayerId)
    }

    fun dismissIncomingInvite() {
        _incomingInvite.value = null
    }

    fun startHostSession(existingSeats: List<Pair<String, String>>? = null, explicitRoomId: String? = null) {
        _role.value = MultiplayerRole.HOST
        _localSeatPlayerId.value = "player_1"
        hostLaunchedMatchId = null
        hostSnapshotSeq = 0L
        refreshTransportLabel()
        val roomId = explicitRoomId
            ?: activeRoomId
            ?: "room_${_localFriendCode.value.ifEmpty { "host" }}_${UUID.randomUUID().toString().take(6)}"
        joinSharedRoomWebSocket(roomId)

        if (existingSeats != null && existingSeats.isNotEmpty()) {
            val currentMap = _hostSeats.value.associateBy { it.seatPlayerId }
            _hostSeats.value = existingSeats.take(MAX_GUEST_SEATS).map { (playerId, playerName) ->
                currentMap[playerId]?.copy(seatName = playerName)
                    ?: PeerSeatState(seatPlayerId = playerId, seatName = playerName)
            }
        } else if (_hostSeats.value.isEmpty()) {
            _hostSeats.value = listOf(
                PeerSeatState(seatPlayerId = "opponent_1", seatName = "Seat 2 (Friend 1)")
            )
        }
    }

    fun currentRoomId(): String? = activeRoomId

    fun startGuestSession() {
        _role.value = MultiplayerRole.GUEST
        _guestStatus.value = PeerSeatStatus.IDLE
        _guestAnswerCode.value = null
        _guestError.value = null
    }

    fun addGuestSeat(): PeerSeatState? {
        val current = _hostSeats.value
        if (current.size >= MAX_GUEST_SEATS) return null
        val usedIds = current.map { it.seatPlayerId }.toSet()
        val candidateIds = listOf("opponent_1", "player_3", "player_4")
        val newPlayerId = candidateIds.firstOrNull { it !in usedIds }
            ?: "player_${current.size + 2}"
        val nextSeatNum = current.size + 2
        val created = PeerSeatState(
            seatPlayerId = newPlayerId,
            seatName = "Seat $nextSeatNum (Friend ${current.size + 1})"
        )
        _hostSeats.value = current + created
        return created
    }

    fun removeGuestSeat(seatPlayerId: String) {
        closeHostSeat(seatPlayerId)
        val removedCode = seatToFriendCode.remove(seatPlayerId)
        remotePresentGuestSeats.remove(seatPlayerId)
        guestPresenceLeaseMs.remove(seatPlayerId)
        if (!removedCode.isNullOrBlank()) {
            closeLanSocketsForFriendCode(removedCode)
        }
        _hostSeats.update { list -> list.filterNot { it.seatPlayerId == seatPlayerId } }
        refreshTransportLabel()
        recomputeHostPresentPlayerIdsAndBroadcast()
    }

    fun reorderGuestSeats(orderedGuestSeatIds: List<String>) {
        _hostSeats.update { current ->
            val byId = current.associateBy { it.seatPlayerId }
            val reordered = orderedGuestSeatIds.mapNotNull { byId[it] }
            val remaining = current.filterNot { it.seatPlayerId in orderedGuestSeatIds.toSet() }
            reordered + remaining
        }
    }

    fun generateHostOfferForSeat(
        seatPlayerId: String,
        matchId: String? = null,
        autoSendToFriendCode: String? = null
    ) {
        scope.launch {
            closeHostSeat(seatPlayerId)
            val effectiveRoomId = matchId ?: activeRoomId ?: "room_${_localFriendCode.value}"
            joinSharedRoomWebSocket(effectiveRoomId)

            updateHostSeat(seatPlayerId) {
                if (it.status == PeerSeatStatus.CONNECTED) it
                else it.copy(
                    status = PeerSeatStatus.GATHERING_ICE,
                    offerCode = null,
                    errorMessage = null
                )
            }

            if (!autoSendToFriendCode.isNullOrBlank()) {
                sendSignalPacketToFriend(
                    targetFriendCode = autoSendToFriendCode,
                    packet = FriendSignalPacket(
                        packetId = UUID.randomUUID().toString(),
                        type = "INVITE",
                        senderCode = _localFriendCode.value,
                        senderName = _localDisplayName.value,
                        targetCode = autoSendToFriendCode,
                        seatPlayerId = seatPlayerId,
                        roomId = effectiveRoomId,
                        lanIp = getLocalIpv4Address(),
                        lanPort = lanServerPort.takeIf { it > 0 }
                    )
                )
            }

            runCatching {
                val factory = ensureFactory()
                val gatheredCandidates = CopyOnWriteArrayList<IceCandidateDto>()
                val gatheringDone = CompletableDeferred<Unit>()
                var offerSent = false

                val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
                    sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
                }

                val pc = factory.createPeerConnection(
                    rtcConfig,
                    object : PeerConnectionObserverAdapter() {
                        override fun onIceCandidate(candidate: IceCandidate?) {
                            if (candidate != null) {
                                val dto = IceCandidateDto(
                                    sdpMid = candidate.sdpMid ?: "",
                                    sdpMLineIndex = candidate.sdpMLineIndex,
                                    sdp = candidate.sdp
                                )
                                gatheredCandidates.add(dto)
                                // Trickle late-arriving STUN/TURN candidates so mobile NAT handshakes complete!
                                if (offerSent && !autoSendToFriendCode.isNullOrBlank()) {
                                    sendTrickleIceCandidate(
                                        targetFriendCode = autoSendToFriendCode,
                                        seatPlayerId = seatPlayerId,
                                        roomId = effectiveRoomId,
                                        candidate = dto
                                    )
                                }
                            }
                        }

                        override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) {
                            if (newState == PeerConnection.IceGatheringState.COMPLETE) {
                                gatheringDone.complete(Unit)
                            }
                        }
                    }
                ) ?: error("Failed to create PeerConnection")

                hostPeerConnections[seatPlayerId] = pc

                val dcInit = DataChannel.Init().apply { ordered = true }
                val dataChannel = pc.createDataChannel(DATA_CHANNEL_LABEL, dcInit)
                registerHostDataChannel(seatPlayerId, dataChannel)

                val offerSdp = pc.awaitCreateOffer(MediaConstraints())
                pc.awaitSetLocalDescription(offerSdp)

                withTimeoutOrNull(ICE_GATHER_TIMEOUT_MS) {
                    gatheringDone.await()
                }
                offerSent = true

                val finalLocalSdp = pc.localDescription ?: offerSdp
                val payload = SignalingPayload(
                    type = "offer",
                    sdp = finalLocalSdp.description,
                    candidates = gatheredCandidates.toList(),
                    seatPlayerId = seatPlayerId,
                    matchId = effectiveRoomId
                )
                val encodedOffer = SignalingCodec.encode(payload)
                updateHostSeat(seatPlayerId) {
                    if (it.status == PeerSeatStatus.CONNECTED) {
                        it.copy(offerCode = encodedOffer)
                    } else {
                        it.copy(
                            status = PeerSeatStatus.OFFER_READY,
                            offerCode = encodedOffer,
                            errorMessage = null
                        )
                    }
                }

                if (!autoSendToFriendCode.isNullOrBlank()) {
                    sendSignalPacketToFriend(
                        targetFriendCode = autoSendToFriendCode,
                        packet = FriendSignalPacket(
                            packetId = UUID.randomUUID().toString(),
                            type = "AUTO_OFFER",
                            senderCode = _localFriendCode.value,
                            senderName = _localDisplayName.value,
                            targetCode = autoSendToFriendCode,
                            seatPlayerId = seatPlayerId,
                            roomId = effectiveRoomId,
                            signalingCode = encodedOffer,
                            lanIp = getLocalIpv4Address(),
                            lanPort = lanServerPort.takeIf { it > 0 }
                        )
                    )
                }
            }.onFailure { err ->
                updateHostSeat(seatPlayerId) {
                    if (it.status == PeerSeatStatus.CONNECTED) it
                    else it.copy(
                        status = PeerSeatStatus.ERROR,
                        errorMessage = err.message ?: "Failed to generate Offer"
                    )
                }
            }
        }
    }

    fun acceptGuestAnswerForSeat(seatPlayerId: String, rawAnswerCode: String) {
        scope.launch {
            updateHostSeat(seatPlayerId) {
                if (it.status == PeerSeatStatus.CONNECTED) it
                else it.copy(status = PeerSeatStatus.CONNECTING, errorMessage = null)
            }

            runCatching {
                val pc = hostPeerConnections[seatPlayerId] ?: return@runCatching
                val payload = SignalingCodec.decode(rawAnswerCode)
                if (!payload.type.equals("answer", ignoreCase = true)) return@runCatching

                val remoteDesc = SessionDescription(SessionDescription.Type.ANSWER, payload.sdp)
                pc.awaitSetRemoteDescription(remoteDesc)

                for (cand in payload.candidates) {
                    pc.addIceCandidate(
                        IceCandidate(cand.sdpMid, cand.sdpMLineIndex, cand.sdp)
                    )
                }
            }
        }
    }

    fun acceptHostOfferAndGenerateAnswer(
        rawOfferCode: String,
        autoSendAnswerToHostCode: String? = null,
        roomId: String? = null
    ) {
        scope.launch {
            closeGuestConnection()
            if (_guestStatus.value != PeerSeatStatus.CONNECTED) {
                _guestStatus.value = PeerSeatStatus.GATHERING_ICE
            }
            _guestAnswerCode.value = null
            _guestError.value = null

            runCatching {
                val offerPayload = SignalingCodec.decode(rawOfferCode)
                require(offerPayload.type.equals("offer", ignoreCase = true)) {
                    "Expected a Host Offer code, but received '${offerPayload.type}'."
                }

                val assignedSeatId = offerPayload.seatPlayerId ?: "opponent_1"
                _localSeatPlayerId.value = assignedSeatId
                _role.value = MultiplayerRole.GUEST

                val effectiveRoomId = roomId ?: offerPayload.matchId
                if (!effectiveRoomId.isNullOrBlank()) {
                    joinSharedRoomWebSocket(effectiveRoomId)
                }

                val factory = ensureFactory()
                val gatheredCandidates = CopyOnWriteArrayList<IceCandidateDto>()
                val gatheringDone = CompletableDeferred<Unit>()
                var answerSent = false

                val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
                    sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
                }

                val pc = factory.createPeerConnection(
                    rtcConfig,
                    object : PeerConnectionObserverAdapter() {
                        override fun onIceCandidate(candidate: IceCandidate?) {
                            if (candidate != null) {
                                val dto = IceCandidateDto(
                                    sdpMid = candidate.sdpMid ?: "",
                                    sdpMLineIndex = candidate.sdpMLineIndex,
                                    sdp = candidate.sdp
                                )
                                gatheredCandidates.add(dto)
                                if (answerSent && !autoSendAnswerToHostCode.isNullOrBlank()) {
                                    sendTrickleIceCandidate(
                                        targetFriendCode = autoSendAnswerToHostCode,
                                        seatPlayerId = assignedSeatId,
                                        roomId = effectiveRoomId,
                                        candidate = dto
                                    )
                                }
                            }
                        }

                        override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) {
                            if (newState == PeerConnection.IceGatheringState.COMPLETE) {
                                gatheringDone.complete(Unit)
                            }
                        }

                        override fun onDataChannel(dataChannel: DataChannel?) {
                            if (dataChannel != null) {
                                registerGuestDataChannel(assignedSeatId, dataChannel)
                            }
                        }
                    }
                ) ?: error("Failed to create Guest PeerConnection")

                guestPeerConnection = pc

                val remoteOffer = SessionDescription(SessionDescription.Type.OFFER, offerPayload.sdp)
                pc.awaitSetRemoteDescription(remoteOffer)

                for (cand in offerPayload.candidates) {
                    pc.addIceCandidate(
                        IceCandidate(cand.sdpMid, cand.sdpMLineIndex, cand.sdp)
                    )
                }

                val answerSdp = pc.awaitCreateAnswer(MediaConstraints())
                pc.awaitSetLocalDescription(answerSdp)

                withTimeoutOrNull(ICE_GATHER_TIMEOUT_MS) {
                    gatheringDone.await()
                }
                answerSent = true

                val finalLocalSdp = pc.localDescription ?: answerSdp
                val answerPayload = SignalingPayload(
                    type = "answer",
                    sdp = finalLocalSdp.description,
                    candidates = gatheredCandidates.toList(),
                    seatPlayerId = assignedSeatId,
                    matchId = effectiveRoomId
                )
                val encodedAnswer = SignalingCodec.encode(answerPayload)
                _guestAnswerCode.value = encodedAnswer

                if (!autoSendAnswerToHostCode.isNullOrBlank()) {
                    sendSignalPacketToFriend(
                        targetFriendCode = autoSendAnswerToHostCode,
                        packet = FriendSignalPacket(
                            packetId = UUID.randomUUID().toString(),
                            type = "AUTO_ANSWER",
                            senderCode = _localFriendCode.value,
                            senderName = _localDisplayName.value,
                            targetCode = autoSendAnswerToHostCode,
                            seatPlayerId = assignedSeatId,
                            roomId = effectiveRoomId,
                            signalingCode = encodedAnswer
                        )
                    )
                }

                if (_guestStatus.value != PeerSeatStatus.CONNECTED) {
                    _guestStatus.value = PeerSeatStatus.CONNECTED
                    onGuestConnectedToHost(assignedSeatId)
                }
            }.onFailure { err ->
                if (_guestStatus.value != PeerSeatStatus.CONNECTED) {
                    _guestStatus.value = PeerSeatStatus.ERROR
                    _guestError.value = err.message ?: "Failed to process Host Offer code"
                }
            }
        }
    }

    /**
     * Fast-path authoritative delta broadcast for routine moves (~200-400 bytes instead of full
     * 200-400 card snapshots). Sent immediately before disk persistence.
     */
    fun broadcastAppliedAction(
        matchId: String,
        actorPlayerId: String,
        action: GameAction,
        clientActionId: String? = null,
        elapsedMatchSeconds: Long = 0L
    ) {
        _role.value = MultiplayerRole.HOST
        _localSeatPlayerId.value = "player_1"
        localMatchElapsedSeconds = maxOf(localMatchElapsedSeconds, elapsedMatchSeconds)
        val compactAction = if (action is GameAction.JoinSeat) {
            action.copy(deckCards = action.deckCards.map { it.copy(allPartsJson = null) })
        } else {
            action
        }
        val seq = synchronized(relayLock) {
            if (hostLaunchedMatchId != matchId) {
                hostLaunchedMatchId = matchId
                hostSnapshotSeq = 1L
            } else {
                hostSnapshotSeq += 1L
            }
            hostSnapshotSeq
        }
        scope.launch {
            val envelope = NetworkEnvelope.AppliedAction(
                matchId = matchId,
                seq = seq,
                actorPlayerId = actorPlayerId,
                action = compactAction,
                clientActionId = clientActionId,
                elapsedMatchSeconds = localMatchElapsedSeconds
            )
            processedEnvelopeIds.add(envelope.envelopeId)
            val (gzipBytes, base64Gzip) = runCatching {
                NetworkEnvelopeCodec.encodeToGzipAndBase64(envelope)
            }.getOrNull() ?: return@launch

            val webRtcCodes = sendGzipToAllHostDataChannels(gzipBytes)
            sendLineOverLan("ENV:$base64Gzip", skipFriendCodes = webRtcCodes)

            if (anyConnectedPeerNeedsRelay()) {
                relayEnvelopePacketToRoomOrInboxes(
                    packet = FriendSignalPacket(
                        packetId = envelope.envelopeId,
                        type = "ENVELOPE",
                        senderCode = _localFriendCode.value,
                        senderName = _localDisplayName.value,
                        roomId = activeRoomId,
                        envelopeBase64 = base64Gzip
                    ),
                    candidateFriendCodes = hostCandidateFriendCodes(),
                    forceRelay = false
                )
            }
        }
    }

    /**
     * Broadcasts the authoritative full [MatchState] from the Host to all connected Guests over:
     * 1. Open WebRTC `DataChannel`s (automatically binary-chunked <= 14 KB per SCTP frame)
     * 2. Open LAN TCP sockets for peers without an open WebRTC channel
     * 3. Shared Room relay topic (only if any connected guest lacks a direct link)
     */
    fun broadcastStateSnapshot(
        matchState: MatchState,
        lastAckedClientActionIds: Map<String, String> = emptyMap(),
        targetSeatIdOnly: String? = null
    ) {
        _role.value = MultiplayerRole.HOST
        _localSeatPlayerId.value = "player_1"
        localMatchElapsedSeconds = maxOf(localMatchElapsedSeconds, matchState.elapsedMatchSeconds)
        val seq = synchronized(relayLock) {
            if (hostLaunchedMatchId != matchState.matchId) {
                hostLaunchedMatchId = matchState.matchId
                hostSnapshotSeq = 1L
            } else if (targetSeatIdOnly == null) {
                hostSnapshotSeq += 1L
            }
            hostSnapshotSeq.coerceAtLeast(1L)
        }
        scope.launch {
            val compactState = matchState.copy(
                cards = matchState.cards.map { it.copy(allPartsJson = null) }
            )
            val envelope = NetworkEnvelope.StateSnapshot(
                matchState = compactState,
                seq = seq,
                lastAckedClientActionIds = lastAckedClientActionIds
            )
            processedEnvelopeIds.add(envelope.envelopeId)

            val (gzipBytes, base64Gzip) = runCatching {
                NetworkEnvelopeCodec.encodeToGzipAndBase64(envelope)
            }.getOrNull() ?: return@launch

            if (targetSeatIdOnly != null) {
                val targetCode = seatToFriendCode[targetSeatIdOnly]
                    ?: _hostSeats.value.firstOrNull { it.seatPlayerId == targetSeatIdOnly }?.friendCode
                val dc = hostDataChannels[targetSeatIdOnly]
                val sentDc = dc.isOpenSafe() && sendGzipToDataChannel(dc!!, gzipBytes)
                var sentLan = false
                if (!sentDc) {
                    sentLan = sendLineOverLan("ENV:$base64Gzip", onlyFriendCode = targetCode).isNotEmpty()
                }
                if (!sentDc && !sentLan && !targetCode.isNullOrBlank()) {
                    postSignalPacketChunked(
                        inboxTopic(targetCode),
                        FriendSignalPacket(
                            packetId = envelope.envelopeId,
                            type = "ENVELOPE",
                            senderCode = _localFriendCode.value,
                            senderName = _localDisplayName.value,
                            targetCode = targetCode,
                            roomId = activeRoomId,
                            envelopeBase64 = base64Gzip
                        )
                    )
                }
                return@launch
            }

            // 1. Direct: every open WebRTC DataChannel (chunked safely for 4-player Commander!)
            val webRtcCodes = sendGzipToAllHostDataChannels(gzipBytes)

            // 2. Direct: LAN TCP sockets for peers not already reached via WebRTC
            sendLineOverLan("ENV:$base64Gzip", skipFriendCodes = webRtcCodes)
            refreshTransportLabel()

            // 3. Fallback: conflated relay ONLY if a peer has no direct link
            if (anyConnectedPeerNeedsRelay()) {
                scheduleSnapshotRelay(
                    FriendSignalPacket(
                        packetId = envelope.envelopeId,
                        type = "ENVELOPE",
                        senderCode = _localFriendCode.value,
                        senderName = _localDisplayName.value,
                        roomId = activeRoomId,
                        envelopeBase64 = base64Gzip
                    )
                )
            }
        }
    }

    /**
     * Broadcasts the authoritative Pre-Match / Post-Match [LobbyRoomState] from Host to all Guests.
     */
    fun broadcastRoomStateSnapshot(
        roomState: LobbyRoomState,
        returnToRoomScreen: Boolean = false,
        roomClosed: Boolean = false
    ) {
        if (_role.value != MultiplayerRole.HOST) return
        scope.launch {
            val seq = synchronized(relayLock) {
                hostRoomSnapshotSeq = maxOf(hostRoomSnapshotSeq + 1L, System.currentTimeMillis())
                hostRoomSnapshotSeq
            }
            val envelope = NetworkEnvelope.RoomStateSnapshot(
                roomState = roomState,
                seq = seq,
                returnToRoomScreen = returnToRoomScreen,
                roomClosed = roomClosed
            )
            processedEnvelopeIds.add(envelope.envelopeId)

            val (gzipBytes, base64Gzip) = runCatching {
                NetworkEnvelopeCodec.encodeToGzipAndBase64(envelope)
            }.getOrNull() ?: return@launch

            val webRtcCodes = sendGzipToAllHostDataChannels(gzipBytes)
            sendLineOverLan("ENV:$base64Gzip", skipFriendCodes = webRtcCodes)

            if (roomClosed || returnToRoomScreen || anyConnectedPeerNeedsRelay()) {
                relayEnvelopePacketToRoomOrInboxes(
                    packet = FriendSignalPacket(
                        packetId = envelope.envelopeId,
                        type = "ENVELOPE",
                        senderCode = _localFriendCode.value,
                        senderName = _localDisplayName.value,
                        roomId = activeRoomId,
                        envelopeBase64 = base64Gzip
                    ),
                    candidateFriendCodes = hostCandidateFriendCodes(),
                    forceRelay = roomClosed
                )
            }
        }
    }

    /**
     * Sends a Guest's Room update (deck selection, Ready toggle, d20 roll, or chat) to the Host.
     */
    fun sendGuestRoomUpdateToHost(update: NetworkEnvelope.GuestRoomUpdate) {
        if (_role.value != MultiplayerRole.GUEST) return
        val senderId = _localSeatPlayerId.value
        val compactUpdate = if (update.deckCards.isNotEmpty()) {
            update.copy(
                senderPlayerId = senderId,
                deckCards = update.deckCards.map { it.copy(allPartsJson = null) }
            )
        } else {
            update.copy(senderPlayerId = senderId)
        }
        sendEnvelopeToHost(
            envelope = compactUpdate,
            senderSeatId = senderId
        )
    }

    /**
     * Sends a [GameAction] from a Guest to the authoritative Host over the fastest available transport.
     */
    fun sendActionRequestToHost(action: GameAction, clientActionId: String? = null) {
        val senderId = _localSeatPlayerId.value
        val compactAction = if (action is GameAction.JoinSeat) {
            action.copy(deckCards = action.deckCards.map { it.copy(allPartsJson = null) })
        } else {
            action
        }
        sendEnvelopeToHost(
            envelope = NetworkEnvelope.ActionRequest(
                senderPlayerId = senderId,
                action = compactAction,
                clientActionId = clientActionId
            ),
            senderSeatId = senderId
        )
    }

    /**
     * Guest asks the Host to re-send the complete current board.
     */
    fun requestFullSyncFromHost() {
        if (_role.value != MultiplayerRole.GUEST) return
        val seatId = _localSeatPlayerId.value
        healTransportsIfNeeded()
        sendEnvelopeToHost(
            envelope = NetworkEnvelope.SyncRequest(senderPlayerId = seatId),
            senderSeatId = seatId,
            forceRelay = true
        )
        if (localAtTabletop) {
            sendEnvelopeToHost(
                envelope = NetworkEnvelope.PeerPresenceUpdate(
                    senderPlayerId = seatId,
                    matchId = localTabletopMatchId ?: guestLastMatchId,
                    isPresentAtTable = true,
                    stateSeq = guestLastSeq,
                    elapsedMatchSeconds = localMatchElapsedSeconds
                ),
                senderSeatId = seatId,
                forceRelay = true
            )
        }
    }

    /**
     * Updates whether this device is actively viewing [matchId] on the Tabletop screen
     * (and foregrounded), immediately notifying peers so the board locks when anyone leaves.
     */
    fun updateLocalTabletopPresence(matchId: String?, isPresent: Boolean) {
        val wasPresent = localAtTabletop
        localAtTabletop = isPresent
        if (matchId != null) {
            localTabletopMatchId = matchId
        }
        startPresenceHeartbeatWatchdogIfNeeded()
        if (isPresent && !wasPresent) {
            healTransportsIfNeeded()
        }
        when (_role.value) {
            MultiplayerRole.HOST -> {
                recomputeHostPresentPlayerIdsAndBroadcast(
                    matchIdHint = matchId,
                    forceRelay = isPresent != wasPresent
                )
                if (isPresent && !wasPresent) {
                    onHostPeerConnected("player_1")
                }
            }
            MultiplayerRole.GUEST -> {
                val seatId = _localSeatPlayerId.value
                _presentTabletopPlayerIds.update { current ->
                    if (isPresent) current else current - seatId
                }
                sendEnvelopeToHost(
                    envelope = NetworkEnvelope.PeerPresenceUpdate(
                        senderPlayerId = seatId,
                        matchId = matchId ?: localTabletopMatchId ?: guestLastMatchId,
                        isPresentAtTable = isPresent,
                        stateSeq = guestLastSeq,
                        elapsedMatchSeconds = localMatchElapsedSeconds
                    ),
                    senderSeatId = seatId,
                    forceRelay = isPresent != wasPresent
                )
                if (isPresent && !wasPresent) {
                    requestFullSyncFromHost()
                }
            }
            MultiplayerRole.SOLO -> {
                _presentTabletopPlayerIds.value = if (isPresent) setOf(_localSeatPlayerId.value) else emptySet()
            }
        }
    }

    private fun startPresenceHeartbeatWatchdogIfNeeded() {
        if (presenceWatchdogJob != null) return
        presenceWatchdogJob = scope.launch {
            var tickCount = 0L
            while (isActive) {
                delay(PRESENCE_HEARTBEAT_INTERVAL_MS)
                tickCount += 1L
                val now = System.currentTimeMillis()
                when (_role.value) {
                    MultiplayerRole.HOST -> {
                        var expiredAny = false
                        for (seatId in remotePresentGuestSeats.toList()) {
                            val lastSeen = guestPresenceLeaseMs[seatId] ?: 0L
                            if (now - lastSeen > PRESENCE_LEASE_TIMEOUT_MS) {
                                remotePresentGuestSeats.remove(seatId)
                                guestPresenceLeaseMs.remove(seatId)
                                expiredAny = true
                            }
                        }
                        if (expiredAny || localAtTabletop || remotePresentGuestSeats.isNotEmpty()) {
                            recomputeHostPresentPlayerIdsAndBroadcast(
                                forceRelay = expiredAny || (tickCount % 3L == 0L)
                            )
                        }
                    }
                    MultiplayerRole.GUEST -> {
                        val hostExpired = "player_1" in _presentTabletopPlayerIds.value &&
                            (now - hostPresenceLeaseMs > PRESENCE_LEASE_TIMEOUT_MS)
                        if (hostExpired) {
                            _presentTabletopPlayerIds.update { it - "player_1" }
                        }
                        if (localAtTabletop) {
                            val seatId = _localSeatPlayerId.value
                            sendEnvelopeToHost(
                                envelope = NetworkEnvelope.PeerPresenceUpdate(
                                    senderPlayerId = seatId,
                                    matchId = localTabletopMatchId ?: guestLastMatchId,
                                    isPresentAtTable = true,
                                    stateSeq = guestLastSeq,
                                    elapsedMatchSeconds = localMatchElapsedSeconds
                                ),
                                senderSeatId = seatId,
                                forceRelay = hostExpired || (tickCount % 3L == 0L)
                            )
                        }
                    }
                    MultiplayerRole.SOLO -> Unit
                }
            }
        }
    }

    private fun healTransportsIfNeeded() {
        val myCode = _localFriendCode.value
        if (myCode.isNotEmpty() && inboxWebSocket == null) {
            startInboxSubscription(myCode)
        }
        val room = activeRoomId
        if (!room.isNullOrBlank() && roomWebSocket == null) {
            joinSharedRoomWebSocket(room)
        }
        sendLanPresenceBroadcast()
        val directCodes = friendCodesWithDirectLink()
        when (_role.value) {
            MultiplayerRole.HOST -> {
                for (seat in _hostSeats.value) {
                    val code = seat.friendCode ?: seatToFriendCode[seat.seatPlayerId] ?: continue
                    if (code.uppercase() !in directCodes) {
                        val online = _onlineFriends.value[code.uppercase()]
                        if (online?.lanIp != null && (online.lanTcpPort ?: 0) > 0) {
                            connectLanSocketToPeer(
                                ip = online.lanIp,
                                port = online.lanTcpPort!!,
                                peerFriendCode = code,
                                seatPlayerId = seat.seatPlayerId,
                                asHost = true
                            )
                        }
                    }
                }
            }
            MultiplayerRole.GUEST -> {
                val hostCode = connectedHostFriendCode ?: return
                if (hostCode.uppercase() !in directCodes) {
                    val online = _onlineFriends.value[hostCode.uppercase()]
                    if (online?.lanIp != null && (online.lanTcpPort ?: 0) > 0) {
                        connectLanSocketToPeer(
                            ip = online.lanIp,
                            port = online.lanTcpPort!!,
                            peerFriendCode = hostCode,
                            seatPlayerId = _localSeatPlayerId.value,
                            asHost = false
                        )
                    }
                }
            }
            MultiplayerRole.SOLO -> Unit
        }
    }

    private fun recomputeHostPresentPlayerIdsAndBroadcast(
        matchIdHint: String? = null,
        forceRelay: Boolean = false
    ) {
        if (_role.value != MultiplayerRole.HOST) return
        val connectedGuestSeatIds = _hostSeats.value
            .filter { it.status == PeerSeatStatus.CONNECTED }
            .map { it.seatPlayerId }
            .toSet()
        val activeGuests = remotePresentGuestSeats.intersect(connectedGuestSeatIds)
        val presentSet = buildSet {
            if (localAtTabletop) add("player_1")
            addAll(activeGuests)
        }
        _presentTabletopPlayerIds.value = presentSet

        val currentSeq = synchronized(relayLock) { hostSnapshotSeq }
        val envelope = NetworkEnvelope.PeerPresenceUpdate(
            senderPlayerId = "player_1",
            matchId = matchIdHint ?: localTabletopMatchId ?: hostLaunchedMatchId,
            isPresentAtTable = localAtTabletop,
            knownPresentPlayerIds = presentSet,
            stateSeq = currentSeq,
            elapsedMatchSeconds = localMatchElapsedSeconds
        )
        scope.launch {
            processedEnvelopeIds.add(envelope.envelopeId)
            val (gzipBytes, base64Gzip) = runCatching {
                NetworkEnvelopeCodec.encodeToGzipAndBase64(envelope)
            }.getOrNull() ?: return@launch

            val webRtcCodes = sendGzipToAllHostDataChannels(gzipBytes)
            sendLineOverLan("ENV:$base64Gzip", skipFriendCodes = webRtcCodes)
            if (forceRelay || anyConnectedPeerNeedsRelay()) {
                relayEnvelopePacketToRoomOrInboxes(
                    packet = FriendSignalPacket(
                        packetId = envelope.envelopeId,
                        type = "ENVELOPE",
                        senderCode = _localFriendCode.value,
                        senderName = _localDisplayName.value,
                        roomId = activeRoomId,
                        envelopeBase64 = base64Gzip
                    ),
                    candidateFriendCodes = hostCandidateFriendCodes(),
                    forceRelay = forceRelay
                )
            }
        }
    }

    private fun sendEnvelopeToHost(
        envelope: NetworkEnvelope,
        senderSeatId: String,
        forceRelay: Boolean = false
    ) {
        scope.launch {
            processedEnvelopeIds.add(envelope.envelopeId)

            val (gzipBytes, base64Gzip) = runCatching {
                NetworkEnvelopeCodec.encodeToGzipAndBase64(envelope)
            }.getOrNull() ?: return@launch

            // 1. Direct: WebRTC DataChannel (preferred, zero double-send if open)
            val channel = guestDataChannel
            val sentViaWebRtc = channel != null && channel.isOpenSafe() &&
                sendGzipToDataChannel(channel, gzipBytes)

            // 2. Direct: LAN TCP sockets (only if WebRTC wasn't used)
            var sentViaLan = false
            if (!sentViaWebRtc) {
                sentViaLan = sendLineOverLan("ENV:$base64Gzip").isNotEmpty()
            }

            // 3. Fallback: ntfy.sh relay to the Host's inbox (only if no direct link or forceRelay)
            if (forceRelay || (!sentViaWebRtc && !sentViaLan)) {
                relayEnvelopePacket(
                    packet = FriendSignalPacket(
                        packetId = envelope.envelopeId,
                        type = "ENVELOPE",
                        senderCode = _localFriendCode.value,
                        senderName = _localDisplayName.value,
                        seatPlayerId = senderSeatId,
                        roomId = activeRoomId,
                        envelopeBase64 = base64Gzip
                    ),
                    candidateFriendCodes = listOfNotNull(connectedHostFriendCode),
                    forceRelay = forceRelay
                )
            }
        }
    }

    private fun sendGzipToDataChannel(channel: DataChannel, gzipBytes: ByteArray): Boolean {
        val frames = DataChannelChunkCodec.encodeFrames(gzipBytes)
        var allOk = true
        for (frame in frames) {
            val ok = runCatching {
                channel.send(DataChannel.Buffer(ByteBuffer.wrap(frame), true))
            }.getOrDefault(false)
            if (!ok) {
                allOk = false
                break
            }
        }
        return allOk
    }

    private fun sendGzipToAllHostDataChannels(gzipBytes: ByteArray): Set<String> {
        val reachedCodes = mutableSetOf<String>()
        val frames = DataChannelChunkCodec.encodeFrames(gzipBytes)
        for ((seatId, channel) in hostDataChannels) {
            if (!channel.isOpenSafe()) continue
            var allOk = true
            for (frame in frames) {
                val ok = runCatching {
                    channel.send(DataChannel.Buffer(ByteBuffer.wrap(frame), true))
                }.getOrDefault(false)
                if (!ok) {
                    allOk = false
                    break
                }
            }
            if (allOk) {
                val code = seatToFriendCode[seatId]
                    ?: _hostSeats.value.firstOrNull { it.seatPlayerId == seatId }?.friendCode
                if (!code.isNullOrBlank()) {
                    reachedCodes.add(code.uppercase())
                }
            }
        }
        return reachedCodes
    }

    private fun hostCandidateFriendCodes(): List<String> =
        (seatToFriendCode.values.toList() + _hostSeats.value.mapNotNull { it.friendCode }).distinct()

    private fun anyConnectedPeerNeedsRelay(): Boolean {
        val direct = friendCodesWithDirectLink()
        val connectedSeats = _hostSeats.value.filter { it.status == PeerSeatStatus.CONNECTED }
        if (connectedSeats.isEmpty()) return false
        return connectedSeats.any { seat ->
            val hasDc = hostDataChannels[seat.seatPlayerId].isOpenSafe()
            val code = (seat.friendCode ?: seatToFriendCode[seat.seatPlayerId])?.uppercase()
            !hasDc && (code == null || code !in direct)
        }
    }

    private fun sendTrickleIceCandidate(
        targetFriendCode: String,
        seatPlayerId: String,
        roomId: String?,
        candidate: IceCandidateDto
    ) {
        val myCode = _localFriendCode.value
        if (myCode.isEmpty() || targetFriendCode.isBlank()) return
        sendSignalPacketToFriend(
            targetFriendCode = targetFriendCode,
            packet = FriendSignalPacket(
                packetId = UUID.randomUUID().toString(),
                type = "ICE_CANDIDATE",
                senderCode = myCode,
                senderName = _localDisplayName.value,
                targetCode = targetFriendCode,
                seatPlayerId = seatPlayerId,
                roomId = roomId,
                iceCandidate = candidate
            )
        )
    }

    private fun DataChannel?.isOpenSafe(): Boolean =
        this != null && runCatching { state() == DataChannel.State.OPEN }.getOrDefault(false)

    /** Writes a line to LAN sockets, pruning dead ones. Returns the friend codes reached. */
    private fun sendLineOverLan(
        line: String,
        skipFriendCodes: Set<String> = emptySet(),
        onlyFriendCode: String? = null
    ): Set<String> {
        val reached = mutableSetOf<String>()
        val targetOnlyUpper = onlyFriendCode?.uppercase()
        for ((key, writer) in activeLanWriters) {
            val peerCodeUpper = lanWriterFriendCodes[key]?.uppercase()
            if (targetOnlyUpper != null && peerCodeUpper != targetOnlyUpper) continue
            if (peerCodeUpper != null && peerCodeUpper in skipFriendCodes) continue
            val ok = runCatching {
                writer.println(line)
                writer.flush()
                !writer.checkError()
            }.getOrDefault(false)
            if (ok) {
                if (peerCodeUpper != null) reached.add(peerCodeUpper)
                else reached.add(key)
            } else {
                activeLanWriters.remove(key)
                lanWriterFriendCodes.remove(key)
                lanWriterSeatIds.remove(key)
            }
        }
        return reached
    }

    private fun hasAnyDirectLink(): Boolean =
        hostDataChannels.values.any { it.isOpenSafe() } ||
            guestDataChannel.isOpenSafe() ||
            activeLanWriters.isNotEmpty()

    private fun friendCodesWithDirectLink(): Set<String> {
        val codes = mutableSetOf<String>()
        for ((seatId, channel) in hostDataChannels) {
            if (channel.isOpenSafe()) {
                val code = seatToFriendCode[seatId]
                    ?: _hostSeats.value.firstOrNull { it.seatPlayerId == seatId }?.friendCode
                code?.let { codes.add(it.uppercase()) }
            }
        }
        if (guestDataChannel.isOpenSafe()) {
            connectedHostFriendCode?.let { codes.add(it.uppercase()) }
        }
        for (key in activeLanWriters.keys) {
            lanWriterFriendCodes[key]?.let { codes.add(it.uppercase()) }
        }
        return codes
    }

    private fun computeSeatTransportType(seat: PeerSeatState): PeerTransportType {
        if (seat.status != PeerSeatStatus.CONNECTED) return PeerTransportType.NONE
        if (hostDataChannels[seat.seatPlayerId].isOpenSafe()) return PeerTransportType.WEBRTC
        val code = (seat.friendCode ?: seatToFriendCode[seat.seatPlayerId])?.uppercase()
        val hasLan = (code != null && lanWriterFriendCodes.values.any { it.equals(code, ignoreCase = true) }) ||
            lanWriterSeatIds.values.any { it == seat.seatPlayerId }
        return if (hasLan) PeerTransportType.LAN else PeerTransportType.RELAY
    }

    private fun refreshTransportLabel() {
        if (_role.value == MultiplayerRole.HOST) {
            _hostSeats.update { seats ->
                seats.map { seat ->
                    val nextType = computeSeatTransportType(seat)
                    if (seat.transportType != nextType) seat.copy(transportType = nextType) else seat
                }
            }
        }
        val dcOpen = hostDataChannels.values.any { it.isOpenSafe() } || guestDataChannel.isOpenSafe()
        val lanOpen = activeLanWriters.isNotEmpty()
        _transportLabel.value = when {
            _role.value == MultiplayerRole.SOLO -> "Offline"
            dcOpen && lanOpen -> "WebRTC + Wi-Fi direct"
            dcOpen -> "WebRTC direct"
            lanOpen -> "Wi-Fi direct"
            else -> "Internet relay"
        }
    }

    /**
     * Broadcasts once to the shared room topic when multiple peers need relay (avoiding 3x duplicate
     * ntfy.sh POSTs), or falls back to per-friend inbox if roomId is missing.
     */
    private fun relayEnvelopePacketToRoomOrInboxes(
        packet: FriendSignalPacket,
        candidateFriendCodes: Collection<String>,
        forceRelay: Boolean = false
    ) {
        val roomId = activeRoomId
        if (!roomId.isNullOrBlank()) {
            val direct = friendCodesWithDirectLink()
            val myCode = _localFriendCode.value
            val needingRelay = candidateFriendCodes
                .map { FriendsRepository.normalizeFriendCode(it) }
                .filter { it.isNotEmpty() && !it.equals(myCode, ignoreCase = true) }
                .distinct()
                .filter { forceRelay || it.uppercase() !in direct }
            if (forceRelay || needingRelay.isNotEmpty() || candidateFriendCodes.isEmpty()) {
                postSignalPacketChunked(roomTopic(roomId), packet)
            }
            return
        }
        relayEnvelopePacket(packet, candidateFriendCodes, forceRelay)
    }

    /**
     * Relays an envelope over ntfy.sh to the given peers' inboxes, skipping peers that already
     * have a direct WebRTC / LAN link (ntfy.sh allows only ~60 burst / 250 daily messages per IP).
     */
    private fun relayEnvelopePacket(
        packet: FriendSignalPacket,
        candidateFriendCodes: Collection<String>,
        forceRelay: Boolean = false
    ) {
        val myCode = _localFriendCode.value
        val targets = candidateFriendCodes
            .map { FriendsRepository.normalizeFriendCode(it) }
            .filter { it.isNotEmpty() && !it.equals(myCode, ignoreCase = true) }
            .distinct()

        if (targets.isEmpty()) {
            val roomId = activeRoomId
            if (!roomId.isNullOrBlank() && (forceRelay || !hasAnyDirectLink())) {
                postSignalPacketChunked(roomTopic(roomId), packet)
            }
            return
        }

        val direct = friendCodesWithDirectLink()
        for (code in targets) {
            if (forceRelay || code.uppercase() !in direct) {
                postSignalPacketChunked(inboxTopic(code), packet.copy(targetCode = code))
            }
        }
    }

    private fun scheduleSnapshotRelay(packet: FriendSignalPacket) {
        synchronized(relayLock) {
            pendingRelayPacket = packet
            if (relayJob != null) return
            relayJob = scope.launch {
                while (true) {
                    delay(SNAPSHOT_RELAY_DEBOUNCE_MS)
                    val latest = synchronized(relayLock) {
                        val next = pendingRelayPacket
                        pendingRelayPacket = null
                        if (next == null) relayJob = null
                        next
                    } ?: break
                    relayEnvelopePacketToRoomOrInboxes(
                        packet = latest,
                        candidateFriendCodes = hostCandidateFriendCodes()
                    )
                }
            }
        }
    }

    private fun startInboxSubscription(myFriendCode: String) {
        if (myFriendCode.isEmpty()) return
        runCatching { inboxWebSocket?.close(1000, "Switching code") }
        val wsUrl = "wss://ntfy.sh/${inboxTopic(myFriendCode)}/ws"
        val request = Request.Builder().url(wsUrl).build()
        inboxWebSocket = okHttpClient.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onMessage(webSocket: WebSocket, text: String) {
                    handleRawNtfyWsMessage(text)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    scope.launch {
                        delay(3_000L)
                        if (_localFriendCode.value == myFriendCode) {
                            startInboxSubscription(myFriendCode)
                        }
                    }
                }
            }
        )
    }

    private fun joinSharedRoomWebSocket(roomId: String) {
        val cleanRoom = roomId.replace(Regex("[^A-Za-z0-9_-]"), "")
        if (cleanRoom.isEmpty() || (activeRoomId == cleanRoom && roomWebSocket != null)) return
        activeRoomId = cleanRoom
        runCatching { roomWebSocket?.close(1000, "Switching room") }
        val wsUrl = "wss://ntfy.sh/${roomTopic(cleanRoom)}/ws"
        val request = Request.Builder().url(wsUrl).build()
        roomWebSocket = okHttpClient.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onMessage(webSocket: WebSocket, text: String) {
                    handleRawNtfyWsMessage(text)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    scope.launch {
                        delay(3_000L)
                        if (activeRoomId == cleanRoom) {
                            roomWebSocket = null
                            joinSharedRoomWebSocket(cleanRoom)
                        }
                    }
                }
            }
        )
    }

    private fun handleRawNtfyWsMessage(rawJsonLine: String) {
        val ntfyObj = runCatching { signalJson.parseToJsonElement(rawJsonLine).jsonObject }.getOrNull() ?: return
        val eventType = ntfyObj["event"]?.jsonPrimitive?.content ?: return
        if (eventType != "message") return
        val messageBody = ntfyObj["message"]?.jsonPrimitive?.content ?: return
        val packet = runCatching {
            signalJson.decodeFromString(FriendSignalPacket.serializer(), messageBody)
        }.getOrNull() ?: return
        handleIncomingSignalPacket(packet)
    }

    private fun handleIncomingSignalPacket(packet: FriendSignalPacket) {
        if (packet.senderCode.equals(_localFriendCode.value, ignoreCase = true)) return
        if (!processedPacketIds.add(packet.packetId)) return

        // Reassemble chunked packets if type == "CHUNK"
        if (packet.type == "CHUNK") {
            val groupId = packet.chunkGroupId ?: return
            val chunkText = packet.chunkData ?: return
            val groupMap = incomingChunkBuffer.getOrPut(groupId) { ConcurrentHashMap() }
            groupMap[packet.chunkIndex] = chunkText
            if (groupMap.size >= packet.totalChunks) {
                incomingChunkBuffer.remove(groupId)
                val fullJson = (0 until packet.totalChunks)
                    .mapNotNull { groupMap[it] }
                    .joinToString("")
                val reassembled = runCatching {
                    signalJson.decodeFromString(FriendSignalPacket.serializer(), fullJson)
                }.getOrNull() ?: return
                handleIncomingSignalPacket(reassembled)
            }
            return
        }

        val senderCode = FriendsRepository.normalizeFriendCode(packet.senderCode)
        if (senderCode.isNotEmpty()) {
            _onlineFriends.update { current ->
                val existing = current[senderCode]
                current + (senderCode to FriendOnlineStatus(
                    friendCode = senderCode,
                    displayName = packet.senderName.ifBlank { existing?.displayName ?: "Friend $senderCode" },
                    isOnline = true,
                    isSameWifiLan = packet.lanIp != null && existing?.isSameWifiLan == true,
                    lanIp = packet.lanIp ?: existing?.lanIp,
                    lanTcpPort = packet.lanPort ?: existing?.lanTcpPort,
                    lastSeenMs = System.currentTimeMillis()
                ))
            }
            onFriendDiscoveredOrUpdated(senderCode, packet.senderName, packet.lanIp)
        }

        if (!packet.roomId.isNullOrBlank() && activeRoomId == null) {
            joinSharedRoomWebSocket(packet.roomId)
        }

        when (packet.type) {
            "HELLO" -> {
                val myCode = _localFriendCode.value
                if (myCode.isNotEmpty()) {
                    scope.launch {
                        sendSignalPacketToFriend(
                            targetFriendCode = senderCode,
                            packet = FriendSignalPacket(
                                packetId = UUID.randomUUID().toString(),
                                type = "HELLO_ACK",
                                senderCode = myCode,
                                senderName = _localDisplayName.value,
                                targetCode = senderCode,
                                lanIp = getLocalIpv4Address(),
                                lanPort = lanServerPort.takeIf { it > 0 }
                            )
                        )
                    }
                }
            }
            "HELLO_ACK" -> Unit
            "FRIEND_REQUEST" -> {
                if (senderCode.isNotEmpty()) {
                    onFriendRequestReceived(senderCode, packet.senderName, packet.lanIp)
                }
            }
            "FRIEND_ACCEPT" -> {
                if (senderCode.isNotEmpty()) {
                    onFriendRequestAccepted(senderCode, packet.senderName, packet.lanIp)
                }
            }
            "FRIEND_DENY" -> {
                if (senderCode.isNotEmpty()) {
                    onFriendRequestDenied(senderCode)
                }
            }
            "INVITE" -> {
                val roomId = packet.roomId ?: return
                val seatId = packet.seatPlayerId ?: "opponent_1"
                joinSharedRoomWebSocket(roomId)

                // If both phones tapped Invite on each other simultaneously, auto-connect!
                val alreadyInvitingSameFriend = _hostSeats.value.any {
                    it.friendCode.equals(senderCode, ignoreCase = true)
                }
                if (alreadyInvitingSameFriend) {
                    // Deterministic tie-breaker: smaller friendCode stays HOST, larger becomes GUEST
                    if (_localFriendCode.value > senderCode) {
                        acceptIncomingFriendInvite(
                            IncomingMatchInvite(
                                inviteId = packet.packetId,
                                hostFriendCode = senderCode,
                                hostDisplayName = packet.senderName,
                                roomId = roomId,
                                assignedSeatPlayerId = seatId,
                                hostLanIp = packet.lanIp,
                                hostLanPort = packet.lanPort
                            )
                        )
                    }
                    return
                }

                _incomingInvite.update { prev ->
                    IncomingMatchInvite(
                        inviteId = packet.packetId,
                        hostFriendCode = senderCode,
                        hostDisplayName = packet.senderName,
                        roomId = roomId,
                        assignedSeatPlayerId = seatId,
                        offerCode = prev?.offerCode,
                        hostLanIp = packet.lanIp ?: prev?.hostLanIp,
                        hostLanPort = packet.lanPort ?: prev?.hostLanPort
                    )
                }
            }
            "AUTO_OFFER" -> {
                val roomId = packet.roomId ?: "room_$senderCode"
                val seatId = packet.seatPlayerId ?: "opponent_1"
                val offerCode = packet.signalingCode ?: return
                joinSharedRoomWebSocket(roomId)

                if (_role.value == MultiplayerRole.GUEST &&
                    connectedHostFriendCode.equals(senderCode, ignoreCase = true)
                ) {
                    acceptHostOfferAndGenerateAnswer(
                        rawOfferCode = offerCode,
                        autoSendAnswerToHostCode = senderCode,
                        roomId = roomId
                    )
                } else {
                    _incomingInvite.value = IncomingMatchInvite(
                        inviteId = packet.packetId,
                        hostFriendCode = senderCode,
                        hostDisplayName = packet.senderName,
                        roomId = roomId,
                        assignedSeatPlayerId = seatId,
                        offerCode = offerCode,
                        hostLanIp = packet.lanIp,
                        hostLanPort = packet.lanPort
                    )
                }
            }
            "AUTO_ANSWER" -> {
                val seatId = packet.seatPlayerId
                    ?: seatToFriendCode.entries.firstOrNull { it.value.equals(senderCode, ignoreCase = true) }?.key
                    ?: "opponent_1"
                seatToFriendCode[seatId] = senderCode
                if (!packet.roomId.isNullOrBlank()) {
                    joinSharedRoomWebSocket(packet.roomId)
                }
                val answerCode = packet.signalingCode
                if (!answerCode.isNullOrBlank()) {
                    acceptGuestAnswerForSeat(seatId, answerCode)
                }
                updateHostSeat(seatId) {
                    it.copy(
                        seatName = "${packet.senderName} ($senderCode)",
                        friendCode = senderCode,
                        status = PeerSeatStatus.CONNECTED,
                        errorMessage = null
                    )
                }
                onHostPeerConnected(seatId)
            }
            "ICE_CANDIDATE" -> {
                val cand = packet.iceCandidate ?: return
                val rtcCand = IceCandidate(cand.sdpMid, cand.sdpMLineIndex, cand.sdp)
                if (_role.value == MultiplayerRole.HOST) {
                    val seatId = packet.seatPlayerId
                        ?: seatToFriendCode.entries.firstOrNull { it.value.equals(senderCode, ignoreCase = true) }?.key
                        ?: return
                    runCatching { hostPeerConnections[seatId]?.addIceCandidate(rtcCand) }
                } else if (_role.value == MultiplayerRole.GUEST) {
                    runCatching { guestPeerConnection?.addIceCandidate(rtcCand) }
                }
            }
            "ENVELOPE" -> {
                val base64 = packet.envelopeBase64 ?: return
                scope.launch(Dispatchers.Default) {
                    val envelope = runCatching {
                        NetworkEnvelopeCodec.decodeFromBase64Gzip(base64)
                    }.getOrNull() ?: return@launch
                    handleDecodedEnvelope(
                        envelope = envelope,
                        senderFriendCode = senderCode,
                        seatHint = packet.seatPlayerId
                    )
                }
            }
        }
    }

    private fun handleDecodedEnvelope(
        envelope: NetworkEnvelope,
        senderFriendCode: String? = null,
        seatHint: String? = null
    ) {
        if (!processedEnvelopeIds.add(envelope.envelopeId)) return
        when (envelope) {
            is NetworkEnvelope.ActionRequest -> {
                // If an ActionRequest (like JoinSeat or a game move) arrives, we are the authoritative Host!
                if (_role.value == MultiplayerRole.SOLO) {
                    _role.value = MultiplayerRole.HOST
                    _localSeatPlayerId.value = "player_1"
                }
                if (_role.value == MultiplayerRole.HOST) {
                    val seatId = seatHint ?: envelope.senderPlayerId
                    if (!senderFriendCode.isNullOrBlank()) {
                        seatToFriendCode[seatId] = senderFriendCode
                    }
                    guestPresenceLeaseMs[seatId] = System.currentTimeMillis()
                    updateHostSeat(seatId) { seat ->
                        seat.copy(
                            status = PeerSeatStatus.CONNECTED,
                            friendCode = senderFriendCode ?: seat.friendCode,
                            errorMessage = null
                        )
                    }
                    onHostReceivedActionRequest(envelope.senderPlayerId, envelope.action, envelope.clientActionId)
                }
            }
            is NetworkEnvelope.AppliedAction -> {
                if (_role.value == MultiplayerRole.HOST) return
                val incomingMatchId = envelope.matchId
                hostPresenceLeaseMs = System.currentTimeMillis()
                if (envelope.elapsedMatchSeconds > 0L) {
                    localMatchElapsedSeconds = maxOf(localMatchElapsedSeconds, envelope.elapsedMatchSeconds)
                    onPeerElapsedTimeSynced(envelope.elapsedMatchSeconds)
                }
                if (guestLastMatchId != incomingMatchId || guestLastSeq <= 0L) {
                    triggerThrottledGapSync()
                    return
                }
                if (envelope.seq <= guestLastSeq) return
                if (envelope.seq > guestLastSeq + 1L) {
                    // Sequence gap detected — request authoritative full snapshot from Host
                    triggerThrottledGapSync()
                    return
                }
                guestLastSeq = envelope.seq
                _role.value = MultiplayerRole.GUEST
                _guestStatus.value = PeerSeatStatus.CONNECTED
                if (!senderFriendCode.isNullOrBlank()) {
                    connectedHostFriendCode = senderFriendCode
                }
                onGuestReceivedAppliedAction(envelope)
            }
            is NetworkEnvelope.SyncRequest -> {
                if (_role.value == MultiplayerRole.HOST) {
                    val seatId = seatHint ?: envelope.senderPlayerId
                    if (!senderFriendCode.isNullOrBlank()) {
                        seatToFriendCode[seatId] = senderFriendCode
                    }
                    guestPresenceLeaseMs[seatId] = System.currentTimeMillis()
                    onHostPeerConnected(seatId)
                    recomputeHostPresentPlayerIdsAndBroadcast(forceRelay = true)
                }
            }
            is NetworkEnvelope.StateSnapshot -> {
                val incomingMatchId = envelope.matchState.matchId

                // Conflict: we already launched our own match as Host. Both phones see the same pair of
                // matchIds, so the lexicographically smaller matchId deterministically stays Host.
                val ownLaunched = hostLaunchedMatchId
                if (_role.value == MultiplayerRole.HOST && ownLaunched != null) {
                    if (ownLaunched == incomingMatchId) return
                    if (ownLaunched < incomingMatchId) {
                        // We win: re-send our board so the other phone joins it as Guest.
                        onHostPeerConnected(seatHint ?: "opponent_1")
                        return
                    }
                    hostLaunchedMatchId = null
                }

                // Drop stale / out-of-order snapshots of the same match
                if (guestLastMatchId == incomingMatchId && envelope.seq in 1..guestLastSeq) return
                if (guestLastMatchId != incomingMatchId) {
                    guestLastMatchId = incomingMatchId
                    guestLastSeq = 0L
                }
                guestLastSeq = maxOf(guestLastSeq, envelope.seq)
                hostPresenceLeaseMs = System.currentTimeMillis()
                if (envelope.matchState.elapsedMatchSeconds > 0L) {
                    localMatchElapsedSeconds = maxOf(localMatchElapsedSeconds, envelope.matchState.elapsedMatchSeconds)
                    onPeerElapsedTimeSynced(envelope.matchState.elapsedMatchSeconds)
                }

                // Deterministically resolve Guest seat via friendCode first, then current seat, then fallback
                val myCode = _localFriendCode.value
                val playerIds = envelope.matchState.players.map { it.playerId }
                val matchedByFriendCode = if (myCode.isNotEmpty()) {
                    envelope.matchState.players.firstOrNull {
                        it.playerId != "player_1" && it.friendCode.equals(myCode, ignoreCase = true)
                    }?.playerId
                } else {
                    null
                }
                val currentSeat = _localSeatPlayerId.value
                val guestSeatId = when {
                    matchedByFriendCode != null -> matchedByFriendCode
                    currentSeat != "player_1" && currentSeat in playerIds -> currentSeat
                    "opponent_1" in playerIds -> "opponent_1"
                    else -> playerIds.firstOrNull { it != "player_1" } ?: "opponent_1"
                }
                _role.value = MultiplayerRole.GUEST
                refreshTransportLabel()
                _localSeatPlayerId.value = guestSeatId
                if (!senderFriendCode.isNullOrBlank()) {
                    connectedHostFriendCode = senderFriendCode
                }
                _guestStatus.value = PeerSeatStatus.CONNECTED
                onGuestReceivedStateSnapshot(envelope.matchState, envelope.lastAckedClientActionIds)

                // If we haven't sent our deck (`JoinSeat`) for this matchId yet, send it now so the Host loads our real deck!
                val matchId = envelope.matchState.matchId
                if (guestJoinedMatchIds.add(matchId)) {
                    onGuestConnectedToHost(guestSeatId)
                }
                if (localAtTabletop) {
                    sendEnvelopeToHost(
                        envelope = NetworkEnvelope.PeerPresenceUpdate(
                            senderPlayerId = guestSeatId,
                            matchId = matchId,
                            isPresentAtTable = true,
                            stateSeq = guestLastSeq,
                            elapsedMatchSeconds = localMatchElapsedSeconds
                        ),
                        senderSeatId = guestSeatId
                    )
                }
            }
            is NetworkEnvelope.PeerPresenceUpdate -> {
                if (_role.value == MultiplayerRole.HOST) {
                    val seatId = seatHint ?: envelope.senderPlayerId
                    if (!senderFriendCode.isNullOrBlank()) {
                        seatToFriendCode[seatId] = senderFriendCode
                    }
                    if (seatId != "player_1") {
                        updateHostSeat(seatId) { seat ->
                            seat.copy(
                                status = PeerSeatStatus.CONNECTED,
                                friendCode = senderFriendCode ?: seat.friendCode,
                                errorMessage = null
                            )
                        }
                        if (envelope.isPresentAtTable) {
                            val wasAbsent = !remotePresentGuestSeats.contains(seatId)
                            remotePresentGuestSeats.add(seatId)
                            guestPresenceLeaseMs[seatId] = System.currentTimeMillis()
                            recomputeHostPresentPlayerIdsAndBroadcast(
                                matchIdHint = envelope.matchId,
                                forceRelay = wasAbsent
                            )
                            val currentHostSeq = synchronized(relayLock) { hostSnapshotSeq }
                            if (wasAbsent || (currentHostSeq > 0L && envelope.stateSeq != currentHostSeq)) {
                                // Guest just returned from phone call/background or has a stale stateSeq: push authoritative snapshot!
                                onHostPeerConnected(seatId)
                            }
                        } else {
                            val wasPresent = remotePresentGuestSeats.remove(seatId)
                            guestPresenceLeaseMs.remove(seatId)
                            recomputeHostPresentPlayerIdsAndBroadcast(
                                matchIdHint = envelope.matchId,
                                forceRelay = wasPresent
                            )
                        }
                    }
                } else if (_role.value == MultiplayerRole.GUEST) {
                    _guestStatus.value = PeerSeatStatus.CONNECTED
                    val mySeat = _localSeatPlayerId.value
                    if (envelope.isPresentAtTable || "player_1" in envelope.knownPresentPlayerIds) {
                        hostPresenceLeaseMs = System.currentTimeMillis()
                    }
                    if (envelope.elapsedMatchSeconds > 0L) {
                        localMatchElapsedSeconds = maxOf(localMatchElapsedSeconds, envelope.elapsedMatchSeconds)
                        onPeerElapsedTimeSynced(envelope.elapsedMatchSeconds)
                    }
                    _presentTabletopPlayerIds.value = if (localAtTabletop) {
                        envelope.knownPresentPlayerIds
                    } else {
                        envelope.knownPresentPlayerIds - mySeat
                    }
                    // Strict sequence check: if Host has a different/newer stateSeq than our guestLastSeq, request full resync!
                    val now = System.currentTimeMillis()
                    val isDesyncedSeq = envelope.stateSeq > 0L && envelope.stateSeq != guestLastSeq
                    if (isDesyncedSeq && now - lastGuestAutoSyncReqMs > 1_500L) {
                        lastGuestAutoSyncReqMs = now
                        requestFullSyncFromHost()
                    } else if (localAtTabletop && envelope.isPresentAtTable && mySeat !in envelope.knownPresentPlayerIds) {
                        sendEnvelopeToHost(
                            envelope = NetworkEnvelope.PeerPresenceUpdate(
                                senderPlayerId = mySeat,
                                matchId = envelope.matchId ?: localTabletopMatchId ?: guestLastMatchId,
                                isPresentAtTable = true,
                                stateSeq = guestLastSeq,
                                elapsedMatchSeconds = localMatchElapsedSeconds
                            ),
                            senderSeatId = mySeat,
                            forceRelay = true
                        )
                    }
                }
            }
            is NetworkEnvelope.RoomStateSnapshot -> {
                if (_role.value != MultiplayerRole.HOST) {
                    _role.value = MultiplayerRole.GUEST
                    refreshTransportLabel()
                    val myCode = _localFriendCode.value
                    val nonHostSeats = envelope.roomState.seats.filter { !it.isHost }
                    val nonHostIds = nonHostSeats.map { it.seatPlayerId }
                    val matchedByFriendCode = if (myCode.isNotEmpty()) {
                        nonHostSeats.firstOrNull { it.friendCode.equals(myCode, ignoreCase = true) }?.seatPlayerId
                    } else {
                        null
                    }
                    val currentSeat = _localSeatPlayerId.value
                    val guestSeatId = when {
                        matchedByFriendCode != null -> matchedByFriendCode
                        currentSeat != "player_1" && currentSeat in nonHostIds -> currentSeat
                        "opponent_1" in nonHostIds -> "opponent_1"
                        else -> nonHostIds.firstOrNull() ?: "opponent_1"
                    }
                    _localSeatPlayerId.value = guestSeatId
                    if (!senderFriendCode.isNullOrBlank()) {
                        connectedHostFriendCode = senderFriendCode
                    }
                    _guestStatus.value = PeerSeatStatus.CONNECTED
                    onGuestReceivedRoomSnapshot(
                        envelope.roomState,
                        envelope.returnToRoomScreen,
                        envelope.roomClosed
                    )
                }
            }
            is NetworkEnvelope.GuestRoomUpdate -> {
                if (_role.value == MultiplayerRole.SOLO) {
                    _role.value = MultiplayerRole.HOST
                    _localSeatPlayerId.value = "player_1"
                }
                if (_role.value == MultiplayerRole.HOST) {
                    val seatId = seatHint ?: envelope.senderPlayerId
                    if (envelope.leaveRoom) {
                        clearHostGuestSeat(seatId)
                        onHostReceivedGuestRoomUpdate(seatId, envelope)
                    } else {
                        if (!senderFriendCode.isNullOrBlank()) {
                            seatToFriendCode[seatId] = senderFriendCode
                        }
                        updateHostSeat(seatId) { seat ->
                            seat.copy(
                                seatName = "${envelope.displayName.ifBlank { "Guest" }}${senderFriendCode?.let { " ($it)" } ?: ""}",
                                status = PeerSeatStatus.CONNECTED,
                                friendCode = senderFriendCode ?: seat.friendCode,
                                errorMessage = null
                            )
                        }
                        onHostReceivedGuestRoomUpdate(seatId, envelope)
                    }
                }
            }
        }
    }

    private fun sendSignalPacketToFriend(targetFriendCode: String, packet: FriendSignalPacket) {
        val cleanTarget = FriendsRepository.normalizeFriendCode(targetFriendCode)
        if (cleanTarget.isEmpty()) return
        postSignalPacketChunked(inboxTopic(cleanTarget), packet)
    }

    /**
     * Posts a [FriendSignalPacket] to `ntfy.sh/$topic`.
     * Automatically splits packets > 2400 characters into numbered `CHUNK` messages so `ntfy.sh`
     * never converts large `JoinSeat` or `StateSnapshot` packets into file attachments!
     */
    private fun postSignalPacketChunked(topic: String, packet: FriendSignalPacket) {
        scope.launch {
            runCatching {
                val fullJson = signalJson.encodeToString(FriendSignalPacket.serializer(), packet)
                if (fullJson.length <= MAX_NTFY_CHUNK_CHARS) {
                    val request = Request.Builder()
                        .url("https://ntfy.sh/$topic")
                        .post(fullJson.toRequestBody("text/plain; charset=utf-8".toMediaType()))
                        .build()
                    okHttpClient.newCall(request).execute().close()
                } else {
                    val chunks = fullJson.chunked(MAX_NTFY_CHUNK_CHARS)
                    val groupId = packet.packetId
                    for ((idx, piece) in chunks.withIndex()) {
                        val chunkPacket = FriendSignalPacket(
                            packetId = "${groupId}_$idx",
                            type = "CHUNK",
                            senderCode = packet.senderCode,
                            senderName = packet.senderName,
                            targetCode = packet.targetCode,
                            roomId = packet.roomId,
                            chunkGroupId = groupId,
                            chunkIndex = idx,
                            totalChunks = chunks.size,
                            chunkData = piece
                        )
                        val chunkBody = signalJson.encodeToString(FriendSignalPacket.serializer(), chunkPacket)
                        val request = Request.Builder()
                            .url("https://ntfy.sh/$topic")
                            .post(chunkBody.toRequestBody("text/plain; charset=utf-8".toMediaType()))
                            .build()
                        okHttpClient.newCall(request).execute().close()
                    }
                }
            }
        }
    }

    private fun triggerThrottledGapSync() {
        val now = System.currentTimeMillis()
        if (now - lastGuestGapSyncMs < 500L) return
        lastGuestGapSyncMs = now
        requestFullSyncFromHost()
    }

    private fun startLanServicesIfNeeded() {
        if (lanServerSocket == null) {
            scope.launch {
                runCatching {
                    val server = ServerSocket(0)
                    lanServerSocket = server
                    lanServerPort = server.localPort
                    while (isActive && !server.isClosed) {
                        val client = server.accept()
                        handleLanSocketConnection(
                            socket = client,
                            peerFriendCodeHint = null,
                            seatPlayerIdHint = null,
                            initiatedAsHost = false
                        )
                    }
                }
            }
        }

        if (lanDiscoveryJob == null) {
            lanDiscoveryJob = scope.launch {
                runCatching {
                    val socket = DatagramSocket(LAN_UDP_PORT, InetAddress.getByName("0.0.0.0")).apply {
                        broadcast = true
                        reuseAddress = true
                    }
                    val buf = ByteArray(2048)
                    while (isActive && !socket.isClosed) {
                        val packet = DatagramPacket(buf, buf.size)
                        socket.receive(packet)
                        val text = String(packet.data, 0, packet.length, Charsets.UTF_8)
                        val parsed = runCatching {
                            signalJson.decodeFromString(FriendSignalPacket.serializer(), text)
                        }.getOrNull()
                        if (parsed != null && !parsed.senderCode.equals(_localFriendCode.value, ignoreCase = true)) {
                            val senderIp = packet.address?.hostAddress ?: parsed.lanIp
                            val senderCode = FriendsRepository.normalizeFriendCode(parsed.senderCode)
                            _onlineFriends.update { map ->
                                map + (senderCode to FriendOnlineStatus(
                                    friendCode = senderCode,
                                    displayName = parsed.senderName,
                                    isOnline = true,
                                    isSameWifiLan = true,
                                    lanIp = senderIp,
                                    lanTcpPort = parsed.lanPort,
                                    lastSeenMs = System.currentTimeMillis()
                                ))
                            }
                            handleIncomingSignalPacket(parsed.copy(lanIp = senderIp))
                        }
                    }
                }
            }
        }
    }

    private fun sendLanPresenceBroadcast() {
        val myCode = _localFriendCode.value
        if (myCode.isEmpty()) return
        scope.launch {
            runCatching {
                val packetObj = FriendSignalPacket(
                    packetId = UUID.randomUUID().toString(),
                    type = "HELLO",
                    senderCode = myCode,
                    senderName = _localDisplayName.value,
                    lanIp = getLocalIpv4Address(),
                    lanPort = lanServerPort.takeIf { it > 0 }
                )
                val bytes = signalJson.encodeToString(FriendSignalPacket.serializer(), packetObj)
                    .toByteArray(Charsets.UTF_8)
                DatagramSocket().use { udp ->
                    udp.broadcast = true
                    val datagram = DatagramPacket(
                        bytes,
                        bytes.size,
                        InetAddress.getByName("255.255.255.255"),
                        LAN_UDP_PORT
                    )
                    udp.send(datagram)
                }
            }
        }
    }

    private fun connectLanSocketToPeer(
        ip: String,
        port: Int,
        peerFriendCode: String,
        seatPlayerId: String,
        asHost: Boolean
    ) {
        scope.launch {
            runCatching {
                val socket = Socket(ip, port).apply { tcpNoDelay = true }
                handleLanSocketConnection(
                    socket = socket,
                    peerFriendCodeHint = peerFriendCode,
                    seatPlayerIdHint = seatPlayerId,
                    initiatedAsHost = asHost
                )
            }
        }
    }

    private fun handleLanSocketConnection(
        socket: Socket,
        peerFriendCodeHint: String?,
        seatPlayerIdHint: String?,
        initiatedAsHost: Boolean
    ) {
        scope.launch {
            runCatching { socket.tcpNoDelay = true }
            val socketKey = "${socket.inetAddress?.hostAddress}:${socket.port}"
            var boundSeatId: String? = seatPlayerIdHint
            var boundFriendCode: String? = peerFriendCodeHint
            runCatching {
                val writer = PrintWriter(socket.getOutputStream(), true)
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                activeLanWriters[socketKey] = writer

                val initialFriendCode = boundFriendCode
                if (!initialFriendCode.isNullOrBlank()) {
                    lanWriterFriendCodes[socketKey] = initialFriendCode
                }
                val initialSeatId = boundSeatId
                if (!initialSeatId.isNullOrBlank()) {
                    lanWriterSeatIds[socketKey] = initialSeatId
                }
                refreshTransportLabel()

                // Send our identity & seat binding
                val myHelloSeat = boundSeatId ?: _localSeatPlayerId.value
                writer.println("HELLO_LAN:${_localFriendCode.value}:$myHelloSeat:${if (initiatedAsHost) "HOST" else "PEER"}")
                writer.flush()

                if (initiatedAsHost && !boundSeatId.isNullOrBlank()) {
                    updateHostSeat(boundSeatId!!) {
                        it.copy(status = PeerSeatStatus.CONNECTED, errorMessage = null)
                    }
                    refreshTransportLabel()
                    onHostPeerConnected(boundSeatId!!)
                }

                while (isActive && !socket.isClosed) {
                    val line = reader.readLine() ?: break
                    when {
                        line.startsWith("HELLO_LAN:") -> {
                            val parts = line.removePrefix("HELLO_LAN:").split(":")
                            val remoteCode = parts.getOrNull(0)?.takeIf { it.isNotBlank() }
                            val remoteSeat = parts.getOrNull(1)?.takeIf { it.isNotBlank() }
                            val remoteMode = parts.getOrNull(2)
                            if (remoteCode != null) {
                                boundFriendCode = remoteCode
                                lanWriterFriendCodes[socketKey] = remoteCode
                            }
                            if (remoteMode == "HOST") {
                                connectedHostFriendCode = remoteCode
                                if (remoteSeat != null && remoteSeat != "player_1") {
                                    boundSeatId = remoteSeat
                                    lanWriterSeatIds[socketKey] = remoteSeat
                                }
                            } else if (_role.value == MultiplayerRole.HOST) {
                                // Match by friendCode first so 3-4P LAN connections never collide on opponent_1!
                                val resolvedSeat = remoteCode?.let { rc ->
                                    seatToFriendCode.entries.firstOrNull {
                                        it.value.equals(rc, ignoreCase = true)
                                    }?.key ?: _hostSeats.value.firstOrNull {
                                        it.friendCode.equals(rc, ignoreCase = true)
                                    }?.seatPlayerId
                                } ?: remoteSeat?.takeIf { it != "player_1" }
                                    ?: boundSeatId
                                    ?: "opponent_1"

                                boundSeatId = resolvedSeat
                                lanWriterSeatIds[socketKey] = resolvedSeat
                                if (remoteCode != null) {
                                    seatToFriendCode[resolvedSeat] = remoteCode
                                }
                                updateHostSeat(resolvedSeat) {
                                    it.copy(
                                        status = PeerSeatStatus.CONNECTED,
                                        friendCode = remoteCode ?: it.friendCode,
                                        errorMessage = null
                                    )
                                }
                                refreshTransportLabel()
                                onHostPeerConnected(resolvedSeat)
                            }
                        }
                        line.startsWith("ENV:") -> {
                            val b64 = line.removePrefix("ENV:").trim()
                            val capturedCode = boundFriendCode
                            val capturedSeat = boundSeatId
                            scope.launch(Dispatchers.Default) {
                                val env = runCatching {
                                    NetworkEnvelopeCodec.decodeFromBase64Gzip(b64)
                                }.getOrNull() ?: return@launch
                                handleDecodedEnvelope(
                                    envelope = env,
                                    senderFriendCode = capturedCode,
                                    seatHint = capturedSeat
                                )
                            }
                        }
                    }
                }
            }
            activeLanWriters.remove(socketKey)
            lanWriterFriendCodes.remove(socketKey)
            lanWriterSeatIds.remove(socketKey)
            runCatching { socket.close() }
            refreshTransportLabel()
            val finalCode = boundFriendCode
            val finalSeat = boundSeatId
            if (_role.value == MultiplayerRole.HOST && !finalSeat.isNullOrBlank()) {
                val stillDirect = hostDataChannels[finalSeat].isOpenSafe() ||
                    (!finalCode.isNullOrBlank() && lanWriterFriendCodes.values.any { it.equals(finalCode, ignoreCase = true) })
                if (!stillDirect) {
                    remotePresentGuestSeats.remove(finalSeat)
                    updateHostSeat(finalSeat) {
                        it.copy(status = PeerSeatStatus.DISCONNECTED)
                    }
                    recomputeHostPresentPlayerIdsAndBroadcast()
                }
            } else if (_role.value == MultiplayerRole.GUEST) {
                if (!guestDataChannel.isOpenSafe() && activeLanWriters.isEmpty()) {
                    _guestStatus.value = PeerSeatStatus.DISCONNECTED
                    _presentTabletopPlayerIds.value = emptySet()
                }
            }
        }
    }

    private fun registerHostDataChannel(seatPlayerId: String, channel: DataChannel) {
        hostDataChannels[seatPlayerId] = channel
        val reassembler = hostChunkReassemblers.computeIfAbsent(seatPlayerId) {
            DataChannelChunkCodec.Reassembler()
        }
        channel.registerObserver(object : DataChannel.Observer {
            override fun onBufferedAmountChange(previousAmount: Long) = Unit

            override fun onStateChange() {
                when (channel.state()) {
                    DataChannel.State.OPEN -> {
                        updateHostSeat(seatPlayerId) {
                            it.copy(status = PeerSeatStatus.CONNECTED, errorMessage = null)
                        }
                        refreshTransportLabel()
                        onHostPeerConnected(seatPlayerId)
                        recomputeHostPresentPlayerIdsAndBroadcast()
                    }
                    DataChannel.State.CLOSED -> {
                        val code = seatToFriendCode[seatPlayerId]
                        val hasLan = !code.isNullOrBlank() &&
                            lanWriterFriendCodes.values.any { it.equals(code, ignoreCase = true) }
                        if (!hasLan) {
                            remotePresentGuestSeats.remove(seatPlayerId)
                            updateHostSeat(seatPlayerId) {
                                it.copy(status = PeerSeatStatus.DISCONNECTED)
                            }
                            recomputeHostPresentPlayerIdsAndBroadcast()
                        }
                        refreshTransportLabel()
                    }
                    else -> Unit
                }
            }

            override fun onMessage(buffer: DataChannel.Buffer) {
                val bytes = ByteArray(buffer.data.remaining())
                buffer.data.get(bytes)
                val isBinary = buffer.binary
                scope.launch(Dispatchers.Default) {
                    val complete = reassembler.accept(bytes) ?: return@launch
                    val envelope = runCatching {
                        NetworkEnvelopeCodec.decodeFromBytes(complete, isGzipped = isBinary)
                    }.getOrNull() ?: return@launch
                    handleDecodedEnvelope(envelope, seatHint = seatPlayerId)
                }
            }
        })
    }

    private fun registerGuestDataChannel(assignedSeatId: String, channel: DataChannel) {
        guestDataChannel = channel
        guestChunkReassembler.clear()
        channel.registerObserver(object : DataChannel.Observer {
            override fun onBufferedAmountChange(previousAmount: Long) = Unit

            override fun onStateChange() {
                when (channel.state()) {
                    DataChannel.State.OPEN -> {
                        _guestStatus.value = PeerSeatStatus.CONNECTED
                        refreshTransportLabel()
                        // Ask for the latest board over the fast direct link
                        requestFullSyncFromHost()
                    }
                    DataChannel.State.CLOSED -> {
                        if (activeLanWriters.isEmpty()) {
                            _guestStatus.value = PeerSeatStatus.DISCONNECTED
                            _presentTabletopPlayerIds.value = emptySet()
                        }
                        refreshTransportLabel()
                    }
                    else -> Unit
                }
            }

            override fun onMessage(buffer: DataChannel.Buffer) {
                val bytes = ByteArray(buffer.data.remaining())
                buffer.data.get(bytes)
                val isBinary = buffer.binary
                scope.launch(Dispatchers.Default) {
                    val complete = guestChunkReassembler.accept(bytes) ?: return@launch
                    val envelope = runCatching {
                        NetworkEnvelopeCodec.decodeFromBytes(complete, isGzipped = isBinary)
                    }.getOrNull() ?: return@launch
                    handleDecodedEnvelope(envelope, seatHint = assignedSeatId)
                }
            }
        })
    }

    private fun updateHostSeat(seatPlayerId: String, transform: (PeerSeatState) -> PeerSeatState) {
        _hostSeats.update { seats ->
            seats.map { seat ->
                if (seat.seatPlayerId == seatPlayerId) transform(seat) else seat
            }
        }
    }

    private fun closeHostSeat(seatPlayerId: String) {
        runCatching { hostDataChannels.remove(seatPlayerId)?.close() }
        runCatching { hostPeerConnections.remove(seatPlayerId)?.close() }
        hostChunkReassemblers.remove(seatPlayerId)?.clear()
    }

    private fun closeLanSocketsForFriendCode(friendCode: String) {
        val matchingLanKeys = lanWriterFriendCodes.filterValues {
            it.equals(friendCode, ignoreCase = true)
        }.keys.toList()
        for (key in matchingLanKeys) {
            runCatching { activeLanWriters.remove(key)?.close() }
            lanWriterFriendCodes.remove(key)
            lanWriterSeatIds.remove(key)
        }
    }

    fun clearHostGuestSeat(seatPlayerId: String) {
        closeHostSeat(seatPlayerId)
        val removedCode = seatToFriendCode.remove(seatPlayerId)
        remotePresentGuestSeats.remove(seatPlayerId)
        guestPresenceLeaseMs.remove(seatPlayerId)
        if (!removedCode.isNullOrBlank()) {
            closeLanSocketsForFriendCode(removedCode)
        }
        _hostSeats.update { seats ->
            seats.mapIndexed { idx, seat ->
                if (seat.seatPlayerId == seatPlayerId) {
                    PeerSeatState(
                        seatPlayerId = seatPlayerId,
                        seatName = "Seat ${idx + 2} (Friend ${idx + 1})",
                        friendCode = null,
                        status = PeerSeatStatus.IDLE,
                        transportType = PeerTransportType.NONE
                    )
                } else {
                    seat
                }
            }
        }
        refreshTransportLabel()
        recomputeHostPresentPlayerIdsAndBroadcast()
    }

    private fun closeGuestConnection() {
        runCatching { guestDataChannel?.close() }
        guestDataChannel = null
        guestChunkReassembler.clear()
        runCatching { guestPeerConnection?.close() }
        guestPeerConnection = null
    }

    fun disconnectAllAndResetToSolo() {
        for (seatId in hostPeerConnections.keys.toList()) {
            closeHostSeat(seatId)
        }
        closeGuestConnection()
        for ((_, writer) in activeLanWriters) {
            runCatching { writer.close() }
        }
        activeLanWriters.clear()
        lanWriterFriendCodes.clear()
        lanWriterSeatIds.clear()
        seatToFriendCode.clear()
        guestJoinedMatchIds.clear()
        remotePresentGuestSeats.clear()
        guestPresenceLeaseMs.clear()
        hostPresenceLeaseMs = 0L
        localMatchElapsedSeconds = 0L
        localAtTabletop = false
        localTabletopMatchId = null
        _presentTabletopPlayerIds.value = emptySet()
        hostLaunchedMatchId = null
        hostSnapshotSeq = 0L
        guestLastMatchId = null
        guestLastSeq = 0L
        synchronized(relayLock) {
            pendingRelayPacket = null
        }
        runCatching { roomWebSocket?.close(1000, "Leaving match") }
        roomWebSocket = null
        activeRoomId = null
        _role.value = MultiplayerRole.SOLO
        _localSeatPlayerId.value = "player_1"
        _guestStatus.value = PeerSeatStatus.IDLE
        _guestAnswerCode.value = null
        _guestError.value = null
        refreshTransportLabel()
    }

    private fun inboxTopic(friendCode: String): String =
        "arena_tabletop_fc_${friendCode.lowercase()}"

    private fun roomTopic(roomId: String): String =
        "arena_tabletop_rm_${roomId.lowercase()}"

    private fun getLocalIpv4Address(): String? {
        return runCatching {
            // Prefer the Wi-Fi interface so LAN peers get a reachable address (not the cellular one)
            val addresses = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                .filter { it.isUp && !it.isLoopback }
                .sortedBy { iface ->
                    val name = iface.name.lowercase()
                    when {
                        name.startsWith("wlan") -> 0
                        name.startsWith("eth") || name.startsWith("swlan") || name.startsWith("ap") -> 1
                        name.startsWith("rmnet") || name.startsWith("ccmni") || name.startsWith("tun") -> 3
                        else -> 2
                    }
                }
                .flatMap { it.inetAddresses.toList() }
                .filterIsInstance<Inet4Address>()
                .filter { !it.isLoopbackAddress }
            (addresses.firstOrNull { it.isSiteLocalAddress } ?: addresses.firstOrNull())?.hostAddress
        }.getOrNull()
    }

    companion object {
        const val MAX_PLAYERS = 4
        const val MAX_GUEST_SEATS = MAX_PLAYERS - 1
        private const val DATA_CHANNEL_LABEL = "mtg-sync"
        private const val ICE_GATHER_TIMEOUT_MS = 1_800L
        private const val LAN_UDP_PORT = 45454
        private const val MAX_NTFY_CHUNK_CHARS = 2400
        private const val SNAPSHOT_RELAY_DEBOUNCE_MS = 140L
        private const val PRESENCE_HEARTBEAT_INTERVAL_MS = 1_800L
        private const val PRESENCE_LEASE_TIMEOUT_MS = 5_200L
    }
}

private open class PeerConnectionObserverAdapter : PeerConnection.Observer {
    override fun onSignalingChange(newState: PeerConnection.SignalingState?) = Unit
    override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) = Unit
    override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
    override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) = Unit
    override fun onIceCandidate(candidate: IceCandidate?) = Unit
    override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit
    override fun onAddStream(stream: MediaStream?) = Unit
    override fun onRemoveStream(stream: MediaStream?) = Unit
    override fun onDataChannel(dataChannel: DataChannel?) = Unit
    override fun onRenegotiationNeeded() = Unit
    override fun onAddTrack(receiver: RtpReceiver?, mediaStreams: Array<out MediaStream>?) = Unit
}

private suspend fun PeerConnection.awaitCreateOffer(
    constraints: MediaConstraints
): SessionDescription = withContext(Dispatchers.IO) {
    suspendCancellableCoroutine { cont ->
        createOffer(
            object : SdpObserver {
                override fun onCreateSuccess(sdp: SessionDescription?) {
                    if (sdp != null && cont.isActive) {
                        cont.resume(sdp)
                    } else if (cont.isActive) {
                        cont.resumeWithException(IllegalStateException("Null Offer SessionDescription"))
                    }
                }
                override fun onSetSuccess() = Unit
                override fun onCreateFailure(error: String?) {
                    if (cont.isActive) {
                        cont.resumeWithException(IllegalStateException(error ?: "createOffer failed"))
                    }
                }
                override fun onSetFailure(error: String?) = Unit
            },
            constraints
        )
    }
}

private suspend fun PeerConnection.awaitCreateAnswer(
    constraints: MediaConstraints
): SessionDescription = withContext(Dispatchers.IO) {
    suspendCancellableCoroutine { cont ->
        createAnswer(
            object : SdpObserver {
                override fun onCreateSuccess(sdp: SessionDescription?) {
                    if (sdp != null && cont.isActive) {
                        cont.resume(sdp)
                    } else if (cont.isActive) {
                        cont.resumeWithException(IllegalStateException("Null Answer SessionDescription"))
                    }
                }
                override fun onSetSuccess() = Unit
                override fun onCreateFailure(error: String?) {
                    if (cont.isActive) {
                        cont.resumeWithException(IllegalStateException(error ?: "createAnswer failed"))
                    }
                }
                override fun onSetFailure(error: String?) = Unit
            },
            constraints
        )
    }
}

private suspend fun PeerConnection.awaitSetLocalDescription(
    sdp: SessionDescription
): Unit = withContext(Dispatchers.IO) {
    suspendCancellableCoroutine { cont ->
        setLocalDescription(
            object : SdpObserver {
                override fun onCreateSuccess(p0: SessionDescription?) = Unit
                override fun onSetSuccess() {
                    if (cont.isActive) cont.resume(Unit)
                }
                override fun onCreateFailure(p0: String?) = Unit
                override fun onSetFailure(error: String?) {
                    if (cont.isActive) {
                        cont.resumeWithException(IllegalStateException(error ?: "setLocalDescription failed"))
                    }
                }
            },
            sdp
        )
    }
}

private suspend fun PeerConnection.awaitSetRemoteDescription(
    sdp: SessionDescription
): Unit = withContext(Dispatchers.IO) {
    suspendCancellableCoroutine { cont ->
        setRemoteDescription(
            object : SdpObserver {
                override fun onCreateSuccess(p0: SessionDescription?) = Unit
                override fun onSetSuccess() {
                    if (cont.isActive) cont.resume(Unit)
                }
                override fun onCreateFailure(p0: String?) = Unit
                override fun onSetFailure(error: String?) {
                    if (cont.isActive) {
                        cont.resumeWithException(IllegalStateException(error ?: "setRemoteDescription failed"))
                    }
                }
            },
            sdp
        )
    }
}
