package com.omnislate.app.data.network

import android.content.Context
import com.omnislate.app.data.persistence.FriendRelationStatus
import com.omnislate.app.data.persistence.FriendsRepository
import com.omnislate.app.data.persistence.SavedFriend
import com.omnislate.app.game.model.GameAction
import com.omnislate.app.game.model.MatchState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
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
import okhttp3.OkHttpClient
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
import java.net.InetSocketAddress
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
    val lastSeenMs: Long = 0L,
    val hostingResumedMatchId: String? = null,
    val hostingRoomId: String? = null,
    val hostingSeatPlayerId: String? = null,
    val hostingStateVersion: Long = 0L,
    val hostingTurnNumber: Int = 0,
    val hostingLastUpdatedMs: Long = 0L,
    val hostingIsLiveInMatch: Boolean = false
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
    val hostLanPort: Int? = null,
    val hostSeatPlayerId: String = "player_1",
    val resumedMatchId: String? = null,
    val resumedStateVersion: Long = 0L,
    val resumedTurnNumber: Int = 0,
    val resumedLastUpdatedMs: Long = 0L,
    val hostIsLiveInMatch: Boolean = false
)

@Serializable
private data class FriendSignalPacket(
    val packetId: String,
    val type: String, // "HELLO", "HELLO_ACK", "INVITE", "AUTO_OFFER", "AUTO_ANSWER", "ICE_CANDIDATE", "ENVELOPE", "CHUNK", "RESUME_JOIN_REQUEST"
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
    val chunkData: String? = null,
    val hostSeatPlayerId: String? = null,
    val resumedMatchId: String? = null,
    val resumedStateVersion: Long = 0L,
    val resumedTurnNumber: Int = 0,
    val resumedLastUpdatedMs: Long = 0L,
    val hostIsLiveInMatch: Boolean = false
)

class WebRtcMultiplayerManager(
    context: Context,
    private val onFriendDiscoveredOrUpdated: (friendCode: String, displayName: String, lanIp: String?) -> Unit,
    private val onFriendRequestReceived: (friendCode: String, displayName: String, lanIp: String?) -> Unit = { _, _, _ -> },
    private val onFriendRequestAccepted: (friendCode: String, displayName: String, lanIp: String?) -> Unit = { _, _, _ -> },
    private val onFriendRequestDenied: (friendCode: String) -> Unit = {},
    private val onHostReceivedActionRequest: (senderPlayerId: String, action: GameAction, clientActionId: String?) -> Unit,
    private val onHostReceivedUndoRequest: (senderPlayerId: String) -> Unit = {},
    private val onHostReceivedGuestRoomUpdate: (senderPlayerId: String, senderFriendCode: String?, update: NetworkEnvelope.GuestRoomUpdate) -> Unit = { _, _, _ -> },
    private val onHostPeerConnected: (seatPlayerId: String) -> Unit,
    private val onGuestReceivedStateSnapshot: (MatchState, Map<String, String>, undoDepth: Int, clearPendingActions: Boolean) -> Unit,
    private val onGuestReceivedReceipt: (matchId: String, id: String) -> Unit = { _, _ -> },
    private val onGuestReceivedAppliedAction: (NetworkEnvelope.AppliedAction) -> Unit = {},
    private val onGuestReceivedRoomSnapshot: (roomState: LobbyRoomState, returnToRoomScreen: Boolean, roomClosed: Boolean) -> Unit = { _, _, _ -> },
    private val onGuestConnectedToHost: (assignedSeatPlayerId: String) -> Unit,
    private val onPeerElapsedTimeSynced: (elapsedSeconds: Long) -> Unit = {},
    private val onAutoYieldedResumeHostToPeer: (IncomingMatchInvite) -> Unit = {},
    private val onHostResumeJoinRequested: (friendCode: String, displayName: String, matchId: String) -> Unit = { _, _, _ -> },
    private val onSupersededHostLaunchMatch: (supersededMatchId: String) -> Unit = {},
    private val iceServerOverride: List<PeerConnection.IceServer>? = null
) {
    private val appContext = context.applicationContext
    private val managerJob = SupervisorJob()
    private val scope = CoroutineScope(managerJob + Dispatchers.IO)
    private val lanSockets = LanSockets()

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
    @Volatile private var connectedHostSeatPlayerId: String = "player_1"

    // Saved-match resume tracking (advertised in HELLO/INVITE so peers can join or resolve simultaneous host attempts)
    @Volatile private var activeResumedMatchId: String? = null
    @Volatile private var activeResumedStateVersion: Long = 0L
    @Volatile private var activeResumedTurnNumber: Int = 0
    @Volatile private var activeResumedLastUpdatedMs: Long = 0L

    // Live-match host metadata (so a Host already IN_MATCH on Tabletop also advertises and accepts 1-tap reconnects!)
    @Volatile private var liveHostedMatchId: String? = null
    @Volatile private var liveHostedStateVersion: Long = 0L
    @Volatile private var liveHostedTurnNumber: Int = 0
    @Volatile private var liveHostedLastUpdatedMs: Long = 0L
    @Volatile private var liveHostedIsInMatch: Boolean = false

    @Volatile private var lastSavedFriendsForPing: List<SavedFriend> = emptyList()
    private var waitingResumeRetryJob: Job? = null
    private var hostResumePresenceJob: Job? = null
    @Volatile private var waitingResumePeerCodes: List<String> = emptyList()
    @Volatile private var waitingResumeLocalVersion: Long = 0L
    @Volatile private var waitingResumeLocalTurn: Int = 0
    @Volatile private var waitingResumeLocalLastUpdatedMs: Long = 0L

    private val _waitingToJoinResumedMatchId = MutableStateFlow<String?>(null)
    val waitingToJoinResumedMatchId: StateFlow<String?> = _waitingToJoinResumedMatchId.asStateFlow()

    // Dual-broker MQTT-over-WebSocket signaling + Unified Bi-Directional LAN TCP sockets
    private val mqttSignalClient: MqttWebSocketSignalClient by lazy {
        MqttWebSocketSignalClient(
            okHttpClient = okHttpClient,
            scope = scope,
            onMessageReceived = { topic, payloadUtf8, retained ->
                handleIncomingMqttMessage(topic, payloadUtf8, retained)
            },
            onAnyBrokerConnected = {
                onSignalBrokerConnected()
            }
        )
    }
    @Volatile private var subscribedInboxCode: String? = null
    @Volatile private var activeRoomId: String? = null
    @Volatile private var subscribedRoomTopic: String? = null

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
        if (!managerJob.isActive) return
        val cleanCode = FriendsRepository.normalizeFriendCode(friendCode)
        _localDisplayName.value = displayName.trim().ifEmpty { "Player" }
        val codeChanged = _localFriendCode.value != cleanCode
        _localFriendCode.value = cleanCode

        if (codeChanged || subscribedInboxCode != cleanCode) {
            startInboxSubscription(cleanCode)
        } else {
            mqttSignalClient.ensureConnected()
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

    private fun effectiveHostedMatchId(): String? =
        if (_role.value == MultiplayerRole.HOST) {
            liveHostedMatchId?.takeIf { it.isNotBlank() }
                ?: activeResumedMatchId?.takeIf { it.isNotBlank() }
                ?: hostLaunchedMatchId?.takeIf { it.isNotBlank() }
        } else {
            null
        }

    private fun effectiveHostedStateVersion(): Long =
        if (liveHostedIsInMatch && liveHostedMatchId != null) liveHostedStateVersion else activeResumedStateVersion

    private fun effectiveHostedTurnNumber(): Int =
        if (liveHostedIsInMatch && liveHostedMatchId != null) liveHostedTurnNumber else activeResumedTurnNumber

    private fun effectiveHostedLastUpdatedMs(): Long =
        if (liveHostedIsInMatch && liveHostedMatchId != null) liveHostedLastUpdatedMs else activeResumedLastUpdatedMs

    private fun effectiveHostedIsLiveInMatch(): Boolean =
        _role.value == MultiplayerRole.HOST && liveHostedIsInMatch && !effectiveHostedMatchId().isNullOrBlank()

    /**
     * Updates the Host's advertised live match metadata so disconnected Guests can detect
     * and reconnect directly into an ongoing Tabletop match with 1 tap.
     */
    fun updateLiveHostedMatchMetadata(matchState: MatchState?, isLiveInMatch: Boolean) {
        if (matchState == null || !isLiveInMatch) {
            liveHostedMatchId = null
            liveHostedStateVersion = 0L
            liveHostedTurnNumber = 0
            liveHostedLastUpdatedMs = 0L
            liveHostedIsInMatch = false
            return
        }
        liveHostedMatchId = matchState.matchId
        liveHostedStateVersion = matchState.stateVersion
        liveHostedTurnNumber = matchState.turnNumber
        liveHostedLastUpdatedMs = matchState.lastUpdatedTimestamp
        liveHostedIsInMatch = true
        stopHostResumePresenceLoop()
    }

    fun pingSavedFriends(savedFriends: List<SavedFriend>) {
        lastSavedFriendsForPing = savedFriends
        val myCode = _localFriendCode.value
        if (myCode.isEmpty()) return
        mqttSignalClient.ensureConnected()
        val myIp = getLocalIpv4Address()
        val hostedMatchId = effectiveHostedMatchId()
        val isAdvertisingMatch = !hostedMatchId.isNullOrBlank()
        val hostedIsLive = effectiveHostedIsLiveInMatch()
        scope.launch {
            sendLanPresenceBroadcast()
            for (friend in savedFriends) {
                val targetCode = FriendsRepository.normalizeFriendCode(friend.friendCode)
                if (targetCode.isEmpty() || targetCode.equals(myCode, ignoreCase = true)) continue
                if (friend.status == FriendRelationStatus.SENT) {
                    // Automatically re-deliver pending outgoing friend requests on Scan / reconnect!
                    val reqPacket = FriendSignalPacket(
                        packetId = UUID.randomUUID().toString(),
                        type = "FRIEND_REQUEST",
                        senderCode = myCode,
                        senderName = _localDisplayName.value,
                        targetCode = targetCode,
                        lanIp = myIp,
                        lanPort = lanServerPort.takeIf { it > 0 }
                    )
                    sendSignalPacketToFriend(targetCode, reqPacket)
                    publishRetainedFriendMailbox(targetCode, myCode, reqPacket)
                } else if (friend.status == FriendRelationStatus.CONFIRMED) {
                    sendSignalPacketToFriend(
                        targetFriendCode = targetCode,
                        packet = FriendSignalPacket(
                            packetId = UUID.randomUUID().toString(),
                            type = "HELLO",
                            senderCode = myCode,
                            senderName = _localDisplayName.value,
                            targetCode = targetCode,
                            roomId = if (isAdvertisingMatch) activeRoomId else null,
                            lanIp = myIp,
                            lanPort = lanServerPort.takeIf { it > 0 },
                            hostSeatPlayerId = if (isAdvertisingMatch) _localSeatPlayerId.value else null,
                            resumedMatchId = if (isAdvertisingMatch) hostedMatchId else null,
                            resumedStateVersion = if (isAdvertisingMatch) effectiveHostedStateVersion() else 0L,
                            resumedTurnNumber = if (isAdvertisingMatch) effectiveHostedTurnNumber() else 0,
                            resumedLastUpdatedMs = if (isAdvertisingMatch) effectiveHostedLastUpdatedMs() else 0L,
                            hostIsLiveInMatch = hostedIsLive
                        )
                    )
                }
            }
        }
    }

    /**
     * Puts this device into Client "Waiting to Join Resume" mode for [matchId], pinging all pod peers
     * repeatedly (every 3s until connected or cancelled) so any peer currently hosting or about to host
     * [matchId] — whether in a Resume Room or live on Tabletop — automatically invites us into our saved seat.
     */
    fun startWaitingToJoinResumedMatch(
        matchId: String,
        peerFriendCodes: Collection<String>,
        localStateVersion: Long = 0L,
        localTurnNumber: Int = 0,
        localLastUpdatedMs: Long = 0L
    ) {
        disconnectAllAndResetToSolo()
        _waitingToJoinResumedMatchId.value = matchId
        waitingResumePeerCodes = peerFriendCodes
            .map { FriendsRepository.normalizeFriendCode(it) }
            .filter { it.isNotEmpty() && !it.equals(_localFriendCode.value, ignoreCase = true) }
            .distinct()
        waitingResumeLocalVersion = localStateVersion
        waitingResumeLocalTurn = localTurnNumber
        waitingResumeLocalLastUpdatedMs = localLastUpdatedMs

        // Subscribe to the deterministic shared room topic immediately so relay packets aren't missed
        joinSharedRoomWebSocket("room_$matchId")

        sendResumeJoinRequestToPeers(
            matchId = matchId,
            peerFriendCodes = waitingResumePeerCodes,
            localStateVersion = localStateVersion,
            localTurnNumber = localTurnNumber,
            localLastUpdatedMs = localLastUpdatedMs
        )

        waitingResumeRetryJob?.cancel()
        waitingResumeRetryJob = scope.launch {
            var attempts = 0
            while (isActive && _waitingToJoinResumedMatchId.value == matchId && attempts < 40) {
                delay(3_000L)
                if (_waitingToJoinResumedMatchId.value != matchId) break
                attempts += 1
                sendLanPresenceBroadcast()
                sendResumeJoinRequestToPeers(
                    matchId = matchId,
                    peerFriendCodes = waitingResumePeerCodes,
                    localStateVersion = waitingResumeLocalVersion,
                    localTurnNumber = waitingResumeLocalTurn,
                    localLastUpdatedMs = waitingResumeLocalLastUpdatedMs
                )
            }
        }
    }

    private fun startHostResumePresenceLoopIfNeeded() {
        hostResumePresenceJob?.cancel()
        val matchId = activeResumedMatchId ?: return
        hostResumePresenceJob = scope.launch {
            var ticks = 0
            while (isActive &&
                _role.value == MultiplayerRole.HOST &&
                activeResumedMatchId == matchId &&
                !liveHostedIsInMatch &&
                ticks < 30
            ) {
                delay(4_000L)
                if (_role.value != MultiplayerRole.HOST || activeResumedMatchId != matchId || liveHostedIsInMatch) {
                    break
                }
                val unconnectedSeats = _hostSeats.value.filter { it.status != PeerSeatStatus.CONNECTED }
                if (unconnectedSeats.isEmpty()) break
                ticks += 1
                sendLanPresenceBroadcast()
                val myCode = _localFriendCode.value
                if (myCode.isEmpty()) continue
                val myIp = getLocalIpv4Address()
                for (seat in unconnectedSeats) {
                    val targetCode = seat.friendCode?.let { FriendsRepository.normalizeFriendCode(it) }
                        ?.takeIf { it.isNotEmpty() && !it.equals(myCode, ignoreCase = true) }
                        ?: continue
                    sendSignalPacketToFriend(
                        targetFriendCode = targetCode,
                        packet = FriendSignalPacket(
                            packetId = UUID.randomUUID().toString(),
                            type = "HELLO",
                            senderCode = myCode,
                            senderName = _localDisplayName.value,
                            targetCode = targetCode,
                            roomId = activeRoomId,
                            lanIp = myIp,
                            lanPort = lanServerPort.takeIf { it > 0 },
                            hostSeatPlayerId = _localSeatPlayerId.value,
                            resumedMatchId = matchId,
                            resumedStateVersion = activeResumedStateVersion,
                            resumedTurnNumber = activeResumedTurnNumber,
                            resumedLastUpdatedMs = activeResumedLastUpdatedMs,
                            hostIsLiveInMatch = false
                        )
                    )
                }
            }
        }
    }

    private fun stopHostResumePresenceLoop() {
        hostResumePresenceJob?.cancel()
        hostResumePresenceJob = null
    }

    private fun stopWaitingResumeRetryLoop() {
        waitingResumeRetryJob?.cancel()
        waitingResumeRetryJob = null
    }

    fun sendResumeJoinRequestToPeers(
        matchId: String,
        peerFriendCodes: Collection<String>,
        localStateVersion: Long = 0L,
        localTurnNumber: Int = 0,
        localLastUpdatedMs: Long = 0L
    ) {
        val myCode = _localFriendCode.value
        if (myCode.isEmpty()) return
        val myIp = getLocalIpv4Address()
        val cleanTargets = peerFriendCodes
            .map { FriendsRepository.normalizeFriendCode(it) }
            .filter { it.isNotEmpty() && !it.equals(myCode, ignoreCase = true) }
            .distinct()
        scope.launch {
            // Also broadcast on LAN UDP so same-Wi-Fi hosts respond immediately
            runCatching {
                val lanPacket = FriendSignalPacket(
                    packetId = UUID.randomUUID().toString(),
                    type = "RESUME_JOIN_REQUEST",
                    senderCode = myCode,
                    senderName = _localDisplayName.value,
                    lanIp = myIp,
                    lanPort = lanServerPort.takeIf { it > 0 },
                    resumedMatchId = matchId,
                    resumedStateVersion = localStateVersion,
                    resumedTurnNumber = localTurnNumber,
                    resumedLastUpdatedMs = localLastUpdatedMs
                )
                val bytes = signalJson.encodeToString(FriendSignalPacket.serializer(), lanPacket)
                    .toByteArray(Charsets.UTF_8)
                DatagramSocket().use { udp ->
                    udp.broadcast = true
                    udp.send(
                        DatagramPacket(
                            bytes,
                            bytes.size,
                            InetAddress.getByName("255.255.255.255"),
                            LAN_UDP_PORT
                        )
                    )
                }
            }
            for (targetCode in cleanTargets) {
                sendSignalPacketToFriend(
                    targetFriendCode = targetCode,
                    packet = FriendSignalPacket(
                        packetId = UUID.randomUUID().toString(),
                        type = "RESUME_JOIN_REQUEST",
                        senderCode = myCode,
                        senderName = _localDisplayName.value,
                        targetCode = targetCode,
                        lanIp = myIp,
                        lanPort = lanServerPort.takeIf { it > 0 },
                        resumedMatchId = matchId,
                        resumedStateVersion = localStateVersion,
                        resumedTurnNumber = localTurnNumber,
                        resumedLastUpdatedMs = localLastUpdatedMs
                    )
                )
            }
        }
    }

    fun cancelWaitingToJoinResumedMatch() {
        stopWaitingResumeRetryLoop()
        _waitingToJoinResumedMatchId.value = null
    }

    fun sendFriendRequestAndPing(friendCode: String) {
        val targetCode = FriendsRepository.normalizeFriendCode(friendCode)
        val myCode = _localFriendCode.value
        if (targetCode.length < 4 || myCode.isEmpty() || targetCode.equals(myCode, ignoreCase = true)) return
        mqttSignalClient.ensureConnected()
        scope.launch {
            val packet = FriendSignalPacket(
                packetId = UUID.randomUUID().toString(),
                type = "FRIEND_REQUEST",
                senderCode = myCode,
                senderName = _localDisplayName.value,
                targetCode = targetCode,
                lanIp = getLocalIpv4Address(),
                lanPort = lanServerPort.takeIf { it > 0 }
            )
            // 1. Live inbox delivery (<100ms if friend is online)
            sendSignalPacketToFriend(targetFriendCode = targetCode, packet = packet)
            // 2. Retained offline mailbox (delivered automatically the instant friend opens the app!)
            publishRetainedFriendMailbox(targetCode, myCode, packet)
            // 3. Same-Wi-Fi LAN UDP delivery (works even without internet)
            sendLanPacketBroadcast(packet)
        }
    }

    fun sendFriendAccept(friendCode: String) {
        val targetCode = FriendsRepository.normalizeFriendCode(friendCode)
        val myCode = _localFriendCode.value
        if (targetCode.length < 4 || myCode.isEmpty() || targetCode.equals(myCode, ignoreCase = true)) return
        mqttSignalClient.ensureConnected()
        scope.launch {
            // Clear the incoming retained request slot on our own mailbox
            mqttSignalClient.clearRetained(friendRequestMailboxTopic(myCode, targetCode))
            val packet = FriendSignalPacket(
                packetId = UUID.randomUUID().toString(),
                type = "FRIEND_ACCEPT",
                senderCode = myCode,
                senderName = _localDisplayName.value,
                targetCode = targetCode,
                lanIp = getLocalIpv4Address(),
                lanPort = lanServerPort.takeIf { it > 0 }
            )
            sendSignalPacketToFriend(targetFriendCode = targetCode, packet = packet)
            publishRetainedFriendMailbox(targetCode, myCode, packet)
            sendLanPacketBroadcast(packet)
        }
    }

    fun sendFriendDeny(friendCode: String) {
        val targetCode = FriendsRepository.normalizeFriendCode(friendCode)
        val myCode = _localFriendCode.value
        if (targetCode.length < 4 || myCode.isEmpty() || targetCode.equals(myCode, ignoreCase = true)) return
        mqttSignalClient.ensureConnected()
        scope.launch {
            // Clear any incoming request they left for us AND any pending outgoing request we left for them
            mqttSignalClient.clearRetained(friendRequestMailboxTopic(myCode, targetCode))
            mqttSignalClient.clearRetained(friendRequestMailboxTopic(targetCode, myCode))
            val packet = FriendSignalPacket(
                packetId = UUID.randomUUID().toString(),
                type = "FRIEND_DENY",
                senderCode = myCode,
                senderName = _localDisplayName.value,
                targetCode = targetCode
            )
            sendSignalPacketToFriend(targetFriendCode = targetCode, packet = packet)
            sendLanPacketBroadcast(packet)
        }
    }

    /**
     * 1-Tap Instant Friend Invite & Connect!
     * Uses one stable Host room ID so up to 3 guests (4 players total) share the same room.
     * Preserves the Host's current seat ID (supports host-swap on resumed matches).
     */
    fun inviteAndConnectFriend(
        friendCode: String,
        friendName: String,
        matchId: String? = null,
        preferredSeatPlayerId: String? = null
    ) {
        val cleanFriendCode = FriendsRepository.normalizeFriendCode(friendCode)
        if (cleanFriendCode.isEmpty() || cleanFriendCode.equals(_localFriendCode.value, ignoreCase = true)) return

        if (_role.value == MultiplayerRole.SOLO) {
            _role.value = MultiplayerRole.HOST
            _localSeatPlayerId.value = "player_1"
        } else {
            _role.value = MultiplayerRole.HOST
        }
        _waitingToJoinResumedMatchId.value = null

        val hostSeatId = _localSeatPlayerId.value
        val existingSeat = _hostSeats.value.firstOrNull {
            it.friendCode.equals(cleanFriendCode, ignoreCase = true)
        } ?: preferredSeatPlayerId?.takeIf { it != hostSeatId }?.let { prefId ->
            _hostSeats.value.firstOrNull {
                it.seatPlayerId == prefId &&
                    (it.friendCode == null || it.friendCode.equals(cleanFriendCode, ignoreCase = true))
            }
        } ?: _hostSeats.value.firstOrNull {
            it.status == PeerSeatStatus.IDLE && it.friendCode == null
        }

        val targetSeatId = if (existingSeat != null) {
            existingSeat.seatPlayerId
        } else if (effectiveHostedMatchId() != null) {
            // In a live or resumed match, never invent an extra phantom seat outside the saved pod
            return
        } else {
            val added = addGuestSeat() ?: return
            added.seatPlayerId
        }

        seatToFriendCode[targetSeatId] = cleanFriendCode

        updateHostSeat(targetSeatId) {
            it.copy(
                seatName = "$friendName ($cleanFriendCode)",
                friendCode = cleanFriendCode,
                status = if (it.status == PeerSeatStatus.CONNECTED) PeerSeatStatus.CONNECTED else PeerSeatStatus.GATHERING_ICE,
                errorMessage = null
            )
        }

        // Reuse the Host's active stable room so inviting Guest #2 / #3 never drops Guest #1!
        val roomId = activeRoomId
            ?: matchId?.let { "room_$it" }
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
     * Called when the Guest taps "Accept & Join Match" on an incoming Friend Match Invite
     * (or automatically when yielding from a simultaneous Host Resume collision).
     */
    fun acceptIncomingFriendInvite(invite: IncomingMatchInvite) {
        // If we were previously hosting (e.g. simultaneous resume tie-break), close host sockets first
        if (_role.value == MultiplayerRole.HOST) {
            for (seatId in hostPeerConnections.keys.toList()) {
                closeHostSeat(seatId)
            }
            for ((_, writer) in activeLanWriters) {
                runCatching { writer.close() }
            }
            activeLanWriters.clear()
            lanWriterFriendCodes.clear()
            lanWriterSeatIds.clear()
            seatToFriendCode.clear()
            remotePresentGuestSeats.clear()
            guestPresenceLeaseMs.clear()
            hostLaunchedMatchId = null
            hostSnapshotSeq = 0L
        }

        stopWaitingResumeRetryLoop()
        stopHostResumePresenceLoop()
        _incomingInvite.value = null
        _waitingToJoinResumedMatchId.value = null
        activeResumedMatchId = null
        activeResumedStateVersion = 0L
        activeResumedTurnNumber = 0
        activeResumedLastUpdatedMs = 0L
        liveHostedMatchId = null
        liveHostedStateVersion = 0L
        liveHostedTurnNumber = 0
        liveHostedLastUpdatedMs = 0L
        liveHostedIsInMatch = false

        // Always reset Guest sequence tracking on a fresh invite/reconnect so the Host's
        // authoritative StateSnapshot is NEVER dropped as stale!
        guestLastMatchId = null
        guestLastSeq = 0L
        guestJoinedMatchIds.clear()

        _role.value = MultiplayerRole.GUEST
        _localSeatPlayerId.value = invite.assignedSeatPlayerId
        connectedHostFriendCode = invite.hostFriendCode
        connectedHostSeatPlayerId = invite.hostSeatPlayerId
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
                signalingCode = null,
                resumedMatchId = invite.resumedMatchId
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

        // 4. Mark Guest connected and immediately send Guest's room status / deck to the Host!
        _guestStatus.value = PeerSeatStatus.CONNECTED
        onGuestConnectedToHost(invite.assignedSeatPlayerId)

        // 5. If Host is already live IN_MATCH on Tabletop, also request an immediate full board snapshot
        if (invite.hostIsLiveInMatch) {
            requestFullSyncFromHost()
        }
    }

    fun dismissIncomingInvite() {
        _incomingInvite.value = null
    }

    fun startHostSession(
        existingSeats: List<PeerSeatState>? = null,
        explicitRoomId: String? = null,
        hostSeatPlayerId: String = "player_1",
        resumedMatchId: String? = null,
        resumedStateVersion: Long = 0L,
        resumedTurnNumber: Int = 0,
        resumedLastUpdatedMs: Long = 0L
    ) {
        stopWaitingResumeRetryLoop()
        _waitingToJoinResumedMatchId.value = null
        _role.value = MultiplayerRole.HOST
        _localSeatPlayerId.value = hostSeatPlayerId
        connectedHostSeatPlayerId = hostSeatPlayerId
        activeResumedMatchId = resumedMatchId
        activeResumedStateVersion = resumedStateVersion
        activeResumedTurnNumber = resumedTurnNumber
        activeResumedLastUpdatedMs = resumedLastUpdatedMs
        liveHostedMatchId = null
        liveHostedStateVersion = 0L
        liveHostedTurnNumber = 0
        liveHostedLastUpdatedMs = 0L
        liveHostedIsInMatch = false
        hostLaunchedMatchId = null
        hostSnapshotSeq = 0L
        refreshTransportLabel()
        val roomId = explicitRoomId
            ?: resumedMatchId?.let { "room_$it" }
            ?: activeRoomId
            ?: "room_${_localFriendCode.value.ifEmpty { "host" }}_${UUID.randomUUID().toString().take(6)}"
        joinSharedRoomWebSocket(roomId)

        if (existingSeats != null && existingSeats.isNotEmpty()) {
            val currentMap = _hostSeats.value.associateBy { it.seatPlayerId }
            val filtered = existingSeats
                .filter { it.seatPlayerId != hostSeatPlayerId }
                .take(MAX_GUEST_SEATS)
            seatToFriendCode.clear()
            _hostSeats.value = filtered.map { template ->
                val normCode = template.friendCode?.let { FriendsRepository.normalizeFriendCode(it) }
                    ?.takeIf { it.isNotEmpty() }
                if (normCode != null) {
                    seatToFriendCode[template.seatPlayerId] = normCode
                }
                val prev = currentMap[template.seatPlayerId]
                if (prev != null && (normCode == null || prev.friendCode.equals(normCode, ignoreCase = true))) {
                    prev.copy(
                        seatName = template.seatName,
                        friendCode = normCode ?: prev.friendCode
                    )
                } else {
                    template.copy(friendCode = normCode)
                }
            }
        } else if (_hostSeats.value.isEmpty() || _hostSeats.value.any { it.seatPlayerId == hostSeatPlayerId }) {
            val defaultGuestSeatId = if (hostSeatPlayerId == "opponent_1") "player_1" else "opponent_1"
            _hostSeats.value = listOf(
                PeerSeatState(seatPlayerId = defaultGuestSeatId, seatName = "Seat 2 (Friend 1)")
            )
        }
        if (resumedMatchId != null) {
            sendLanPresenceBroadcast()
            startHostResumePresenceLoopIfNeeded()
        } else {
            stopHostResumePresenceLoop()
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
        val hostSeatId = _localSeatPlayerId.value
        val usedIds = current.map { it.seatPlayerId }.toSet() + hostSeatId
        val candidateIds = listOf("player_1", "opponent_1", "player_3", "player_4")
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
                val hostedMatchId = effectiveHostedMatchId()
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
                        lanPort = lanServerPort.takeIf { it > 0 },
                        hostSeatPlayerId = _localSeatPlayerId.value,
                        resumedMatchId = hostedMatchId,
                        resumedStateVersion = effectiveHostedStateVersion(),
                        resumedTurnNumber = effectiveHostedTurnNumber(),
                        resumedLastUpdatedMs = effectiveHostedLastUpdatedMs(),
                        hostIsLiveInMatch = effectiveHostedIsLiveInMatch()
                    )
                )
            }

            runCatching {
                val factory = ensureFactory()
                val gatheredCandidates = CopyOnWriteArrayList<IceCandidateDto>()
                val gatheringDone = CompletableDeferred<Unit>()
                var offerSent = false

                val rtcConfig = PeerConnection.RTCConfiguration(iceServerOverride ?: iceServers).apply {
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
                    val hostedMatchId = effectiveHostedMatchId()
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
                            lanPort = lanServerPort.takeIf { it > 0 },
                            hostSeatPlayerId = _localSeatPlayerId.value,
                            resumedMatchId = hostedMatchId,
                            resumedStateVersion = effectiveHostedStateVersion(),
                            resumedTurnNumber = effectiveHostedTurnNumber(),
                            resumedLastUpdatedMs = effectiveHostedLastUpdatedMs(),
                            hostIsLiveInMatch = effectiveHostedIsLiveInMatch()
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

                val rtcConfig = PeerConnection.RTCConfiguration(iceServerOverride ?: iceServers).apply {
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
        elapsedMatchSeconds: Long = 0L,
        undoDepth: Int = 0
    ) {
        _role.value = MultiplayerRole.HOST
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
                elapsedMatchSeconds = localMatchElapsedSeconds,
                undoDepth = undoDepth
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
        targetSeatIdOnly: String? = null,
        undoDepth: Int = 0,
        clearPendingActions: Boolean = false
    ) {
        _role.value = MultiplayerRole.HOST
        matchState.effectiveHostPlayerId()?.let { hostId ->
            if (hostId.isNotBlank()) {
                _localSeatPlayerId.value = hostId
                connectedHostSeatPlayerId = hostId
            }
        }
        updateLiveHostedMatchMetadata(matchState, isLiveInMatch = true)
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
                lastAckedClientActionIds = lastAckedClientActionIds,
                undoDepth = undoDepth,
                clearPendingActions = clearPendingActions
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
        val myCode = _localFriendCode.value.takeIf { it.isNotEmpty() }
        val compactUpdate = if (update.deckCards.isNotEmpty()) {
            update.copy(
                senderPlayerId = senderId,
                senderFriendCode = update.senderFriendCode ?: myCode,
                deckCards = update.deckCards.map { it.copy(allPartsJson = null) }
            )
        } else {
            update.copy(
                senderPlayerId = senderId,
                senderFriendCode = update.senderFriendCode ?: myCode
            )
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
     * Sends a sandbox undo request from a Guest to the authoritative Host.
     */
    fun sendUndoRequestToHost() {
        if (_role.value != MultiplayerRole.GUEST) return
        val senderId = _localSeatPlayerId.value
        sendEnvelopeToHost(
            envelope = NetworkEnvelope.UndoRequest(senderPlayerId = senderId),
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
            envelope = NetworkEnvelope.SyncRequest(
                senderPlayerId = seatId,
                senderFriendCode = _localFriendCode.value.takeIf { it.isNotEmpty() },
                matchId = localTabletopMatchId ?: guestLastMatchId
            ),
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
                    onHostPeerConnected(_localSeatPlayerId.value)
                }
            }
            MultiplayerRole.GUEST -> {
                val seatId = _localSeatPlayerId.value
                _presentTabletopPlayerIds.update { current ->
                    if (isPresent) current + seatId else current - seatId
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
            while (isActive) {
                delay(PRESENCE_HEARTBEAT_INTERVAL_MS)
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
                                forceRelay = expiredAny
                            )
                        }
                    }
                    MultiplayerRole.GUEST -> {
                        val hostSeat = connectedHostSeatPlayerId
                        val hostExpired = hostSeat in _presentTabletopPlayerIds.value &&
                            (now - hostPresenceLeaseMs > PRESENCE_LEASE_TIMEOUT_MS)
                        if (hostExpired) {
                            _presentTabletopPlayerIds.update { it - hostSeat }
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
                                forceRelay = hostExpired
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
        if (myCode.isNotEmpty() && subscribedInboxCode != myCode) {
            startInboxSubscription(myCode)
        } else {
            mqttSignalClient.ensureConnected()
        }
        val room = activeRoomId
        if (!room.isNullOrBlank() && subscribedRoomTopic != roomTopic(room)) {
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
        val hostSeatId = _localSeatPlayerId.value
        val connectedGuestSeatIds = _hostSeats.value
            .filter { it.status == PeerSeatStatus.CONNECTED }
            .map { it.seatPlayerId }
            .toSet()
        val activeGuests = remotePresentGuestSeats.intersect(connectedGuestSeatIds)
        val presentSet = buildSet {
            if (localAtTabletop) add(hostSeatId)
            addAll(activeGuests)
        }
        _presentTabletopPlayerIds.value = presentSet

        val currentSeq = synchronized(relayLock) { hostSnapshotSeq }
        val envelope = NetworkEnvelope.PeerPresenceUpdate(
            senderPlayerId = hostSeatId,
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
        val prevCode = subscribedInboxCode
        if (prevCode != null && !prevCode.equals(myFriendCode, ignoreCase = true)) {
            mqttSignalClient.unsubscribe(inboxTopic(prevCode))
            mqttSignalClient.unsubscribe(friendRequestWildcardTopic(prevCode))
        }
        subscribedInboxCode = myFriendCode
        mqttSignalClient.start(myFriendCode)
        mqttSignalClient.subscribe(inboxTopic(myFriendCode))
        mqttSignalClient.subscribe(friendRequestWildcardTopic(myFriendCode))
    }

    private fun onSignalBrokerConnected() {
        if (lastSavedFriendsForPing.isNotEmpty()) {
            pingSavedFriends(lastSavedFriendsForPing)
        } else {
            sendLanPresenceBroadcast()
        }
        val waitingMatchId = _waitingToJoinResumedMatchId.value
        if (!waitingMatchId.isNullOrBlank() && waitingResumePeerCodes.isNotEmpty()) {
            sendResumeJoinRequestToPeers(
                matchId = waitingMatchId,
                peerFriendCodes = waitingResumePeerCodes,
                localStateVersion = waitingResumeLocalVersion,
                localTurnNumber = waitingResumeLocalTurn,
                localLastUpdatedMs = waitingResumeLocalLastUpdatedMs
            )
        }
    }

    private fun joinSharedRoomWebSocket(roomId: String) {
        val cleanRoom = roomId.replace(Regex("[^A-Za-z0-9_-]"), "")
        if (cleanRoom.isEmpty()) return
        val newTopic = roomTopic(cleanRoom)
        if (activeRoomId == cleanRoom && subscribedRoomTopic == newTopic) {
            mqttSignalClient.ensureConnected()
            return
        }
        subscribedRoomTopic?.let { oldTopic ->
            if (oldTopic != newTopic) {
                mqttSignalClient.unsubscribe(oldTopic)
            }
        }
        activeRoomId = cleanRoom
        subscribedRoomTopic = newTopic
        val myCode = _localFriendCode.value
        if (myCode.isNotEmpty()) {
            mqttSignalClient.start(myCode)
        }
        mqttSignalClient.subscribe(newTopic)
    }

    private fun handleIncomingMqttMessage(topic: String, payloadUtf8: String, retained: Boolean) {
        if (!managerJob.isActive) return
        if (payloadUtf8.isBlank()) return
        val packet = runCatching {
            signalJson.decodeFromString(FriendSignalPacket.serializer(), payloadUtf8)
        }.getOrNull() ?: return
        handleIncomingSignalPacket(packet)
        // Consume one-shot retained FRIEND_ACCEPT / FRIEND_DENY mailbox notifications once delivered
        if (retained && topic.contains("/fr/") && (packet.type == "FRIEND_ACCEPT" || packet.type == "FRIEND_DENY")) {
            mqttSignalClient.clearRetained(topic)
        }
    }

    private fun handleIncomingSignalPacket(packet: FriendSignalPacket) {
        val myCode = _localFriendCode.value
        if (packet.senderCode.equals(myCode, ignoreCase = true)) return
        if (packet.targetCode.isNotBlank() && myCode.isNotEmpty() &&
            !packet.targetCode.equals(myCode, ignoreCase = true)
        ) {
            return
        }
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
        val isMailboxPacket = packet.type == "FRIEND_REQUEST" ||
            packet.type == "FRIEND_ACCEPT" ||
            packet.type == "FRIEND_DENY"
        if (senderCode.isNotEmpty() && !isMailboxPacket) {
            val isPresencePacket = packet.type == "HELLO" || packet.type == "HELLO_ACK" ||
                packet.type == "INVITE" || packet.type == "AUTO_OFFER"
            _onlineFriends.update { current ->
                val existing = current[senderCode]
                current + (senderCode to FriendOnlineStatus(
                    friendCode = senderCode,
                    displayName = FriendsRepository.pickBetterDisplayName(
                        existing = existing?.displayName,
                        incoming = packet.senderName,
                        fallback = "Friend $senderCode"
                    ),
                    isOnline = true,
                    isSameWifiLan = packet.lanIp != null && existing?.isSameWifiLan == true,
                    lanIp = packet.lanIp ?: existing?.lanIp,
                    lanTcpPort = packet.lanPort ?: existing?.lanTcpPort,
                    lastSeenMs = System.currentTimeMillis(),
                    hostingResumedMatchId = if (isPresencePacket) packet.resumedMatchId else existing?.hostingResumedMatchId,
                    hostingRoomId = if (isPresencePacket) (packet.roomId ?: existing?.hostingRoomId) else existing?.hostingRoomId,
                    hostingSeatPlayerId = if (isPresencePacket) packet.hostSeatPlayerId else existing?.hostingSeatPlayerId,
                    hostingStateVersion = if (isPresencePacket) packet.resumedStateVersion else (existing?.hostingStateVersion ?: 0L),
                    hostingTurnNumber = if (isPresencePacket) packet.resumedTurnNumber else (existing?.hostingTurnNumber ?: 0),
                    hostingLastUpdatedMs = if (isPresencePacket) packet.resumedLastUpdatedMs else (existing?.hostingLastUpdatedMs ?: 0L),
                    hostingIsLiveInMatch = if (isPresencePacket) packet.hostIsLiveInMatch else (existing?.hostingIsLiveInMatch ?: false)
                ))
            }
            onFriendDiscoveredOrUpdated(senderCode, packet.senderName, packet.lanIp)
        }

        if (!packet.roomId.isNullOrBlank() && activeRoomId == null && packet.type != "HELLO" && packet.type != "HELLO_ACK") {
            joinSharedRoomWebSocket(packet.roomId)
        }

        when (packet.type) {
            "HELLO" -> {
                val myCode = _localFriendCode.value
                val hostedMatchId = effectiveHostedMatchId()
                val isAdvertisingMatch = !hostedMatchId.isNullOrBlank()
                val hostedIsLive = effectiveHostedIsLiveInMatch()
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
                                roomId = if (isAdvertisingMatch) activeRoomId else null,
                                lanIp = getLocalIpv4Address(),
                                lanPort = lanServerPort.takeIf { it > 0 },
                                hostSeatPlayerId = if (isAdvertisingMatch) _localSeatPlayerId.value else null,
                                resumedMatchId = if (isAdvertisingMatch) hostedMatchId else null,
                                resumedStateVersion = if (isAdvertisingMatch) effectiveHostedStateVersion() else 0L,
                                resumedTurnNumber = if (isAdvertisingMatch) effectiveHostedTurnNumber() else 0,
                                resumedLastUpdatedMs = if (isAdvertisingMatch) effectiveHostedLastUpdatedMs() else 0L,
                                hostIsLiveInMatch = hostedIsLive
                            )
                        )
                    }
                }
                handlePeerAdvertisingResumedMatch(senderCode = senderCode, packet = packet)
                // If we are waiting in a PRE_MATCH Resume Room and an unconnected pod friend just came online,
                // automatically re-send their invite so they never miss it!
                val resumeRoomMatch = activeResumedMatchId
                if (_role.value == MultiplayerRole.HOST &&
                    !resumeRoomMatch.isNullOrBlank() &&
                    !hostedIsLive &&
                    packet.resumedMatchId == null &&
                    _hostSeats.value.any {
                        it.friendCode.equals(senderCode, ignoreCase = true) &&
                            it.status != PeerSeatStatus.CONNECTED
                    }
                ) {
                    onHostResumeJoinRequested(senderCode, packet.senderName, resumeRoomMatch)
                }
            }
            "HELLO_ACK" -> {
                handlePeerAdvertisingResumedMatch(senderCode = senderCode, packet = packet)
            }
            "RESUME_JOIN_REQUEST" -> {
                val requestedMatchId = packet.resumedMatchId
                val hostedMatchId = effectiveHostedMatchId()
                if (!requestedMatchId.isNullOrBlank() &&
                    _role.value == MultiplayerRole.HOST &&
                    hostedMatchId == requestedMatchId &&
                    senderCode.isNotEmpty()
                ) {
                    onHostResumeJoinRequested(senderCode, packet.senderName, requestedMatchId)
                }
            }
            "FRIEND_REQUEST" -> {
                if (senderCode.isNotEmpty()) {
                    onFriendRequestReceived(senderCode, packet.senderName, packet.lanIp)
                }
            }
            "FRIEND_ACCEPT" -> {
                if (senderCode.isNotEmpty()) {
                    val myCode = _localFriendCode.value
                    if (myCode.isNotEmpty()) {
                        // Consume & clear the retained mailbox slot so stale old FRIEND_ACCEPT packets
                        // never replay on future app launches and overwrite newer display names!
                        scope.launch {
                            mqttSignalClient.clearRetained(friendRequestMailboxTopic(myCode, senderCode))
                        }
                    }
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
                val hostSeatId = packet.hostSeatPlayerId ?: "player_1"
                val inviteObj = IncomingMatchInvite(
                    inviteId = packet.packetId,
                    hostFriendCode = senderCode,
                    hostDisplayName = packet.senderName,
                    roomId = roomId,
                    assignedSeatPlayerId = seatId,
                    hostLanIp = packet.lanIp,
                    hostLanPort = packet.lanPort,
                    hostSeatPlayerId = hostSeatId,
                    resumedMatchId = packet.resumedMatchId,
                    resumedStateVersion = packet.resumedStateVersion,
                    resumedTurnNumber = packet.resumedTurnNumber,
                    resumedLastUpdatedMs = packet.resumedLastUpdatedMs,
                    hostIsLiveInMatch = packet.hostIsLiveInMatch
                )

                // 1. If we tapped "Resume Match" / "Reconnect" waiting for this exact matchId, auto-accept!
                if (!packet.resumedMatchId.isNullOrBlank() &&
                    _waitingToJoinResumedMatchId.value == packet.resumedMatchId
                ) {
                    onAutoYieldedResumeHostToPeer(inviteObj)
                    return
                }

                // 1b. If we are ALREADY a Guest in this exact match (e.g., Host restarted or network bounced),
                // auto-accept the reconnect invite seamlessly!
                if (_role.value == MultiplayerRole.GUEST &&
                    !packet.resumedMatchId.isNullOrBlank() &&
                    (guestLastMatchId == packet.resumedMatchId || localTabletopMatchId == packet.resumedMatchId)
                ) {
                    onAutoYieldedResumeHostToPeer(inviteObj)
                    return
                }

                // 2. Simultaneous Host collision for the exact same matchId (Resume Room OR live match):
                //    Live IN_MATCH host always wins; otherwise fresher save (or smaller friendCode) wins!
                val myHostedMatch = effectiveHostedMatchId()
                if (_role.value == MultiplayerRole.HOST &&
                    !myHostedMatch.isNullOrBlank() &&
                    myHostedMatch == packet.resumedMatchId
                ) {
                    val shouldYield = MatchResumeCoordinator.shouldYieldSimultaneousResumeHost(
                        localFriendCode = _localFriendCode.value,
                        localVersion = effectiveHostedStateVersion(),
                        localTurn = effectiveHostedTurnNumber(),
                        localTimestamp = effectiveHostedLastUpdatedMs(),
                        peerFriendCode = senderCode,
                        peerVersion = packet.resumedStateVersion,
                        peerTurn = packet.resumedTurnNumber,
                        peerTimestamp = packet.resumedLastUpdatedMs,
                        localIsLiveInMatch = effectiveHostedIsLiveInMatch(),
                        peerIsLiveInMatch = packet.hostIsLiveInMatch
                    )
                    if (shouldYield) {
                        onAutoYieldedResumeHostToPeer(inviteObj)
                    } else {
                        // We stay Host — re-invite them so they yield to our authoritative session!
                        onHostResumeJoinRequested(senderCode, packet.senderName, myHostedMatch)
                    }
                    return
                }

                // 3. Standard simultaneous new-match Invite tie-breaker
                val alreadyInvitingSameFriend = _role.value == MultiplayerRole.HOST &&
                    _hostSeats.value.any { it.friendCode.equals(senderCode, ignoreCase = true) }
                if (alreadyInvitingSameFriend) {
                    if (_localFriendCode.value > senderCode) {
                        onAutoYieldedResumeHostToPeer(inviteObj)
                    }
                    return
                }

                joinSharedRoomWebSocket(roomId)
                _incomingInvite.update { prev ->
                    inviteObj.copy(
                        offerCode = if (prev?.hostFriendCode.equals(senderCode, ignoreCase = true) && prev?.roomId == roomId) {
                            prev.offerCode
                        } else {
                            null
                        },
                        hostLanIp = packet.lanIp ?: prev?.hostLanIp,
                        hostLanPort = packet.lanPort ?: prev?.hostLanPort
                    )
                }
            }
            "AUTO_OFFER" -> {
                val roomId = packet.roomId ?: "room_$senderCode"
                val seatId = packet.seatPlayerId ?: "opponent_1"
                val hostSeatId = packet.hostSeatPlayerId ?: "player_1"
                val offerCode = packet.signalingCode ?: return
                val inviteObj = IncomingMatchInvite(
                    inviteId = packet.packetId,
                    hostFriendCode = senderCode,
                    hostDisplayName = packet.senderName,
                    roomId = roomId,
                    assignedSeatPlayerId = seatId,
                    offerCode = offerCode,
                    hostLanIp = packet.lanIp,
                    hostLanPort = packet.lanPort,
                    hostSeatPlayerId = hostSeatId,
                    resumedMatchId = packet.resumedMatchId,
                    resumedStateVersion = packet.resumedStateVersion,
                    resumedTurnNumber = packet.resumedTurnNumber,
                    resumedLastUpdatedMs = packet.resumedLastUpdatedMs,
                    hostIsLiveInMatch = packet.hostIsLiveInMatch
                )

                val myHostedMatch = effectiveHostedMatchId()
                if (_role.value == MultiplayerRole.GUEST &&
                    connectedHostFriendCode.equals(senderCode, ignoreCase = true)
                ) {
                    joinSharedRoomWebSocket(roomId)
                    acceptHostOfferAndGenerateAnswer(
                        rawOfferCode = offerCode,
                        autoSendAnswerToHostCode = senderCode,
                        roomId = roomId
                    )
                } else if (!packet.resumedMatchId.isNullOrBlank() &&
                    _waitingToJoinResumedMatchId.value == packet.resumedMatchId
                ) {
                    onAutoYieldedResumeHostToPeer(inviteObj)
                } else if (_role.value == MultiplayerRole.GUEST &&
                    !packet.resumedMatchId.isNullOrBlank() &&
                    (guestLastMatchId == packet.resumedMatchId || localTabletopMatchId == packet.resumedMatchId)
                ) {
                    onAutoYieldedResumeHostToPeer(inviteObj)
                } else if (_role.value == MultiplayerRole.HOST &&
                    !myHostedMatch.isNullOrBlank() &&
                    myHostedMatch == packet.resumedMatchId
                ) {
                    val shouldYield = MatchResumeCoordinator.shouldYieldSimultaneousResumeHost(
                        localFriendCode = _localFriendCode.value,
                        localVersion = effectiveHostedStateVersion(),
                        localTurn = effectiveHostedTurnNumber(),
                        localTimestamp = effectiveHostedLastUpdatedMs(),
                        peerFriendCode = senderCode,
                        peerVersion = packet.resumedStateVersion,
                        peerTurn = packet.resumedTurnNumber,
                        peerTimestamp = packet.resumedLastUpdatedMs,
                        localIsLiveInMatch = effectiveHostedIsLiveInMatch(),
                        peerIsLiveInMatch = packet.hostIsLiveInMatch
                    )
                    if (shouldYield) {
                        onAutoYieldedResumeHostToPeer(inviteObj)
                    } else {
                        // We stay Host — re-invite them so they yield cleanly!
                        onHostResumeJoinRequested(senderCode, packet.senderName, myHostedMatch)
                    }
                } else {
                    joinSharedRoomWebSocket(roomId)
                    _incomingInvite.value = inviteObj
                }
            }
            "AUTO_ANSWER" -> {
                if (_role.value != MultiplayerRole.HOST) return
                val hostSeatId = _localSeatPlayerId.value
                val seatId = seatToFriendCode.entries
                    .firstOrNull { it.value.equals(senderCode, ignoreCase = true) }?.key
                    ?: _hostSeats.value.firstOrNull { it.friendCode.equals(senderCode, ignoreCase = true) }?.seatPlayerId
                    ?: packet.seatPlayerId?.takeIf { it != hostSeatId }
                    ?: _hostSeats.value.firstOrNull { it.friendCode == null }?.seatPlayerId
                    ?: return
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

    private fun handlePeerAdvertisingResumedMatch(
        senderCode: String,
        packet: FriendSignalPacket
    ) {
        val advertisedMatchId = packet.resumedMatchId ?: return
        if (senderCode.isEmpty()) return

        // If we are actively waiting to join this exact match as a Client, ping the Host to invite us!
        if (_waitingToJoinResumedMatchId.value == advertisedMatchId) {
            sendResumeJoinRequestToPeers(
                matchId = advertisedMatchId,
                peerFriendCodes = listOf(senderCode)
            )
            return
        }

        // If we are ALSO hosting the exact same matchId (Resume Room OR live match), converge automatically!
        val myHostedMatch = effectiveHostedMatchId()
        if (_role.value == MultiplayerRole.HOST && myHostedMatch == advertisedMatchId) {
            val shouldYield = MatchResumeCoordinator.shouldYieldSimultaneousResumeHost(
                localFriendCode = _localFriendCode.value,
                localVersion = effectiveHostedStateVersion(),
                localTurn = effectiveHostedTurnNumber(),
                localTimestamp = effectiveHostedLastUpdatedMs(),
                peerFriendCode = senderCode,
                peerVersion = packet.resumedStateVersion,
                peerTurn = packet.resumedTurnNumber,
                peerTimestamp = packet.resumedLastUpdatedMs,
                localIsLiveInMatch = effectiveHostedIsLiveInMatch(),
                peerIsLiveInMatch = packet.hostIsLiveInMatch
            )
            if (shouldYield) {
                // Ask the winning Host to send us an invite into our exact saved seat
                sendResumeJoinRequestToPeers(
                    matchId = advertisedMatchId,
                    peerFriendCodes = listOf(senderCode),
                    localStateVersion = effectiveHostedStateVersion(),
                    localTurnNumber = effectiveHostedTurnNumber(),
                    localLastUpdatedMs = effectiveHostedLastUpdatedMs()
                )
            } else {
                // We win Host priority — invite them so they converge into our session!
                onHostResumeJoinRequested(senderCode, packet.senderName, advertisedMatchId)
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
                if (_role.value == MultiplayerRole.SOLO) {
                    _role.value = MultiplayerRole.HOST
                    _localSeatPlayerId.value = "player_1"
                }
                if (_role.value == MultiplayerRole.HOST) {
                    val hostSeatId = _localSeatPlayerId.value
                    val resolvedSeatId = resolveHostGuestSeatId(
                        senderFriendCode = senderFriendCode,
                        seatHint = seatHint,
                        envelopeSeatId = envelope.senderPlayerId,
                        hostSeatId = hostSeatId
                    )
                    if (!senderFriendCode.isNullOrBlank()) {
                        seatToFriendCode[resolvedSeatId] = senderFriendCode
                    }
                    guestPresenceLeaseMs[resolvedSeatId] = System.currentTimeMillis()
                    updateHostSeat(resolvedSeatId) { seat ->
                        seat.copy(
                            status = PeerSeatStatus.CONNECTED,
                            friendCode = senderFriendCode ?: seat.friendCode,
                            errorMessage = null
                        )
                    }
                    onHostReceivedActionRequest(resolvedSeatId, envelope.action, envelope.clientActionId)
                }
            }
            is NetworkEnvelope.UndoRequest -> {
                if (_role.value == MultiplayerRole.HOST) {
                    val hostSeatId = _localSeatPlayerId.value
                    val resolvedSeatId = resolveHostGuestSeatId(
                        senderFriendCode = senderFriendCode,
                        seatHint = seatHint,
                        envelopeSeatId = envelope.senderPlayerId,
                        hostSeatId = hostSeatId
                    )
                    if (!senderFriendCode.isNullOrBlank()) {
                        seatToFriendCode[resolvedSeatId] = senderFriendCode
                    }
                    guestPresenceLeaseMs[resolvedSeatId] = System.currentTimeMillis()
                    onHostReceivedUndoRequest(resolvedSeatId)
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
                    val hostSeatId = _localSeatPlayerId.value
                    val effectiveCode = senderFriendCode ?: envelope.senderFriendCode
                    val seatId = resolveHostGuestSeatId(
                        senderFriendCode = effectiveCode,
                        seatHint = seatHint,
                        envelopeSeatId = envelope.senderPlayerId,
                        hostSeatId = hostSeatId
                    )
                    if (!effectiveCode.isNullOrBlank()) {
                        seatToFriendCode[seatId] = effectiveCode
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
                        val fallbackSeat = seatHint ?: _hostSeats.value.firstOrNull()?.seatPlayerId ?: "opponent_1"
                        onHostPeerConnected(fallbackSeat)
                        return
                    }
                    hostLaunchedMatchId = null
                    liveHostedMatchId = null
                    liveHostedIsInMatch = false
                    onSupersededHostLaunchMatch(ownLaunched)
                }

                // A targeted rejection has the current sequence. Only consume the receipt.
                // Never replay the snapshot or an old undo at the same sequence.
                when (envelope.disposition(guestLastMatchId, guestLastSeq)) {
                    SnapshotDisposition.IGNORE -> return
                    SnapshotDisposition.RECEIPT_ONLY -> {
                        envelope.lastAckedClientActionIds[_localSeatPlayerId.value]?.let { id ->
                            onGuestReceivedReceipt(incomingMatchId, id)
                        }
                        return
                    }
                    SnapshotDisposition.REPLACE -> Unit
                }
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

                // Resolve Host & Guest seat dynamically (supports host-swap where "player_1" can be a Guest!)
                val snapshotHostSeatId = envelope.matchState.effectiveHostPlayerId() ?: "player_1"
                connectedHostSeatPlayerId = snapshotHostSeatId
                val guestSeatId = MatchResumeCoordinator.resolveGuestSeatFromMatchSnapshot(
                    matchState = envelope.matchState,
                    localFriendCode = _localFriendCode.value,
                    currentSeatId = _localSeatPlayerId.value,
                    localDisplayName = _localDisplayName.value
                )
                _waitingToJoinResumedMatchId.value = null
                activeResumedMatchId = null
                _role.value = MultiplayerRole.GUEST
                refreshTransportLabel()
                _localSeatPlayerId.value = guestSeatId
                if (!senderFriendCode.isNullOrBlank()) {
                    connectedHostFriendCode = senderFriendCode
                }
                _guestStatus.value = PeerSeatStatus.CONNECTED
                onGuestReceivedStateSnapshot(
                    envelope.matchState,
                    envelope.lastAckedClientActionIds,
                    envelope.undoDepth,
                    envelope.clearPendingActions
                )

                // If we haven't sent our deck (`JoinSeat`) for this matchId yet, notify ViewModel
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
                    val hostSeatId = _localSeatPlayerId.value
                    val seatId = resolveHostGuestSeatId(
                        senderFriendCode = senderFriendCode,
                        seatHint = seatHint,
                        envelopeSeatId = envelope.senderPlayerId,
                        hostSeatId = hostSeatId
                    )
                    if (!senderFriendCode.isNullOrBlank()) {
                        seatToFriendCode[seatId] = senderFriendCode
                    }
                    if (seatId != hostSeatId) {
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
                    val hostSeatId = envelope.senderPlayerId.takeIf { it.isNotBlank() && it != mySeat }
                        ?: connectedHostSeatPlayerId
                    connectedHostSeatPlayerId = hostSeatId
                    if (envelope.isPresentAtTable || hostSeatId in envelope.knownPresentPlayerIds) {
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
                    _waitingToJoinResumedMatchId.value = null
                    refreshTransportLabel()
                    connectedHostSeatPlayerId = envelope.roomState.effectiveHostSeatId()
                    val guestSeatId = MatchResumeCoordinator.resolveGuestSeatFromRoomSnapshot(
                        roomState = envelope.roomState,
                        localFriendCode = _localFriendCode.value,
                        currentSeatId = _localSeatPlayerId.value,
                        localDisplayName = _localDisplayName.value
                    )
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
                    val hostSeatId = _localSeatPlayerId.value
                    val effectiveFriendCode = senderFriendCode ?: envelope.senderFriendCode
                    val seatId = resolveHostGuestSeatId(
                        senderFriendCode = effectiveFriendCode,
                        seatHint = seatHint,
                        envelopeSeatId = envelope.senderPlayerId,
                        hostSeatId = hostSeatId
                    )
                    if (envelope.leaveRoom) {
                        if (effectiveHostedMatchId() != null) {
                            disconnectHostGuestSeatPreservingIdentity(seatId)
                        } else {
                            clearHostGuestSeat(seatId)
                        }
                        onHostReceivedGuestRoomUpdate(seatId, effectiveFriendCode, envelope)
                    } else {
                        val isResumedRoom = !activeResumedMatchId.isNullOrBlank()
                        // In a resumed room, let MainViewModel verify identity before binding friendCode to a seat
                        if (!isResumedRoom) {
                            if (!effectiveFriendCode.isNullOrBlank()) {
                                seatToFriendCode[seatId] = effectiveFriendCode
                            }
                            updateHostSeat(seatId) { seat ->
                                seat.copy(
                                    seatName = "${envelope.displayName.ifBlank { "Guest" }}${effectiveFriendCode?.let { " ($it)" } ?: ""}",
                                    status = PeerSeatStatus.CONNECTED,
                                    friendCode = effectiveFriendCode ?: seat.friendCode,
                                    errorMessage = null
                                )
                            }
                        }
                        onHostReceivedGuestRoomUpdate(seatId, effectiveFriendCode, envelope)
                    }
                }
            }
        }
    }

    /**
     * Resolves which non-host seat an incoming Guest packet belongs to, preferring persistent
     * [senderFriendCode] over socket hints so 3–4P host-swap sessions never collide on seat IDs.
     */
    private fun resolveHostGuestSeatId(
        senderFriendCode: String?,
        seatHint: String?,
        envelopeSeatId: String,
        hostSeatId: String
    ): String {
        val normCode = MatchResumeCoordinator.normalizeCode(senderFriendCode)
        if (normCode.isNotEmpty()) {
            seatToFriendCode.entries
                .firstOrNull { MatchResumeCoordinator.normalizeCode(it.value) == normCode && it.key != hostSeatId }
                ?.key?.let { return it }
            _hostSeats.value
                .firstOrNull { MatchResumeCoordinator.normalizeCode(it.friendCode) == normCode && it.seatPlayerId != hostSeatId }
                ?.seatPlayerId?.let { return it }
        }
        val validSeatIds = _hostSeats.value.map { it.seatPlayerId }.toSet()
        if (!seatHint.isNullOrBlank() && seatHint != hostSeatId && seatHint in validSeatIds) {
            return seatHint
        }
        if (envelopeSeatId.isNotBlank() && envelopeSeatId != hostSeatId && envelopeSeatId in validSeatIds) {
            return envelopeSeatId
        }
        return envelopeSeatId.takeIf { it.isNotBlank() && it != hostSeatId }
            ?: _hostSeats.value.firstOrNull()?.seatPlayerId
            ?: "opponent_1"
    }

    /**
     * Called by Host after [MatchResumeCoordinator] verifies an incoming Guest's saved seat,
     * binding the verified friendCode & Connected status to that exact seat.
     */
    fun confirmVerifiedResumedGuestSeat(
        seatPlayerId: String,
        friendCode: String?,
        displayName: String
    ) {
        if (_role.value != MultiplayerRole.HOST) return
        val normCode = MatchResumeCoordinator.normalizeCode(friendCode).takeIf { it.isNotEmpty() }
        if (normCode != null) {
            seatToFriendCode[seatPlayerId] = normCode
        }
        updateHostSeat(seatPlayerId) { seat ->
            seat.copy(
                seatName = "$displayName${normCode?.let { " ($it)" } ?: ""}",
                friendCode = normCode ?: seat.friendCode,
                status = PeerSeatStatus.CONNECTED,
                errorMessage = null
            )
        }
        refreshTransportLabel()
    }

    private fun sendSignalPacketToFriend(targetFriendCode: String, packet: FriendSignalPacket) {
        val cleanTarget = FriendsRepository.normalizeFriendCode(targetFriendCode)
        if (cleanTarget.isEmpty()) return
        postSignalPacketChunked(inboxTopic(cleanTarget), packet)
    }

    private fun publishRetainedFriendMailbox(
        targetFriendCode: String,
        senderFriendCode: String,
        packet: FriendSignalPacket
    ) {
        val cleanTarget = FriendsRepository.normalizeFriendCode(targetFriendCode)
        val cleanSender = FriendsRepository.normalizeFriendCode(senderFriendCode)
        if (cleanTarget.isEmpty() || cleanSender.isEmpty()) return
        runCatching {
            val payloadJson = signalJson.encodeToString(FriendSignalPacket.serializer(), packet)
            mqttSignalClient.publish(
                topic = friendRequestMailboxTopic(cleanTarget, cleanSender),
                payloadUtf8 = payloadJson,
                retain = true
            )
        }
    }

    private fun sendLanPacketBroadcast(packet: FriendSignalPacket) {
        runCatching {
            val bytes = signalJson.encodeToString(FriendSignalPacket.serializer(), packet)
                .toByteArray(Charsets.UTF_8)
            DatagramSocket().use { udp ->
                udp.broadcast = true
                udp.send(
                    DatagramPacket(
                        bytes,
                        bytes.size,
                        InetAddress.getByName("255.255.255.255"),
                        LAN_UDP_PORT
                    )
                )
            }
        }
    }

    /**
     * Publishes a [FriendSignalPacket] over persistent dual-broker MQTT WebSockets.
     * Automatically splits oversized packets (> 48 KB) into numbered `CHUNK` messages so even huge
     * 4-player Commander snapshots deliver cleanly with zero daily rate limits.
     */
    private fun postSignalPacketChunked(topic: String, packet: FriendSignalPacket) {
        scope.launch {
            runCatching {
                val fullJson = signalJson.encodeToString(FriendSignalPacket.serializer(), packet)
                if (fullJson.length <= MAX_SIGNAL_CHUNK_CHARS) {
                    mqttSignalClient.publish(topic, fullJson, retain = false)
                } else {
                    val chunks = fullJson.chunked(MAX_SIGNAL_CHUNK_CHARS)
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
                        mqttSignalClient.publish(topic, chunkBody, retain = false)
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
                    if (!lanSockets.track(server)) return@launch
                    lanServerSocket = server
                    lanServerPort = server.localPort
                    while (isActive && !server.isClosed) {
                        val client = server.accept()
                        if (!lanSockets.track(client)) return@launch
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
                    if (!lanSockets.track(socket)) return@launch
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
                                val prev = map[senderCode]
                                map + (senderCode to FriendOnlineStatus(
                                    friendCode = senderCode,
                                    displayName = FriendsRepository.pickBetterDisplayName(
                                        existing = prev?.displayName,
                                        incoming = parsed.senderName,
                                        fallback = "Friend $senderCode"
                                    ),
                                    isOnline = true,
                                    isSameWifiLan = true,
                                    lanIp = senderIp,
                                    lanTcpPort = parsed.lanPort,
                                    lastSeenMs = System.currentTimeMillis(),
                                    hostingResumedMatchId = if (parsed.type == "HELLO") parsed.resumedMatchId else prev?.hostingResumedMatchId,
                                    hostingRoomId = if (parsed.type == "HELLO") (parsed.roomId ?: prev?.hostingRoomId) else prev?.hostingRoomId,
                                    hostingSeatPlayerId = if (parsed.type == "HELLO") parsed.hostSeatPlayerId else prev?.hostingSeatPlayerId,
                                    hostingStateVersion = if (parsed.type == "HELLO") parsed.resumedStateVersion else (prev?.hostingStateVersion ?: 0L),
                                    hostingTurnNumber = if (parsed.type == "HELLO") parsed.resumedTurnNumber else (prev?.hostingTurnNumber ?: 0),
                                    hostingLastUpdatedMs = if (parsed.type == "HELLO") parsed.resumedLastUpdatedMs else (prev?.hostingLastUpdatedMs ?: 0L),
                                    hostingIsLiveInMatch = if (parsed.type == "HELLO") parsed.hostIsLiveInMatch else (prev?.hostingIsLiveInMatch ?: false)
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
        val hostedMatchId = effectiveHostedMatchId()
        val isAdvertisingMatch = !hostedMatchId.isNullOrBlank()
        val hostedIsLive = effectiveHostedIsLiveInMatch()
        scope.launch {
            runCatching {
                val packetObj = FriendSignalPacket(
                    packetId = UUID.randomUUID().toString(),
                    type = "HELLO",
                    senderCode = myCode,
                    senderName = _localDisplayName.value,
                    roomId = if (isAdvertisingMatch) activeRoomId else null,
                    lanIp = getLocalIpv4Address(),
                    lanPort = lanServerPort.takeIf { it > 0 },
                    hostSeatPlayerId = if (isAdvertisingMatch) _localSeatPlayerId.value else null,
                    resumedMatchId = if (isAdvertisingMatch) hostedMatchId else null,
                    resumedStateVersion = if (isAdvertisingMatch) effectiveHostedStateVersion() else 0L,
                    resumedTurnNumber = if (isAdvertisingMatch) effectiveHostedTurnNumber() else 0,
                    resumedLastUpdatedMs = if (isAdvertisingMatch) effectiveHostedLastUpdatedMs() else 0L,
                    hostIsLiveInMatch = hostedIsLive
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
            val socket = Socket()
            if (!lanSockets.track(socket)) return@launch
            runCatching {
                socket.connect(InetSocketAddress(ip, port), 8_000)
                handleLanSocketConnection(
                    socket = socket,
                    peerFriendCodeHint = peerFriendCode,
                    seatPlayerIdHint = seatPlayerId,
                    initiatedAsHost = asHost
                )
            }.onFailure { lanSockets.release(socket) }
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
                                if (remoteSeat != null && remoteSeat != connectedHostSeatPlayerId) {
                                    boundSeatId = remoteSeat
                                    lanWriterSeatIds[socketKey] = remoteSeat
                                }
                            } else if (_role.value == MultiplayerRole.HOST) {
                                val hostSeatId = _localSeatPlayerId.value
                                // Match by friendCode first so 3-4P host-swap LAN connections never collide!
                                val resolvedSeat = resolveHostGuestSeatId(
                                    senderFriendCode = remoteCode,
                                    seatHint = boundSeatId,
                                    envelopeSeatId = remoteSeat?.takeIf { it != hostSeatId } ?: "",
                                    hostSeatId = hostSeatId
                                )

                                boundSeatId = resolvedSeat
                                lanWriterSeatIds[socketKey] = resolvedSeat
                                if (remoteCode != null && activeResumedMatchId == null) {
                                    seatToFriendCode[resolvedSeat] = remoteCode
                                }
                                if (activeResumedMatchId == null) {
                                    updateHostSeat(resolvedSeat) {
                                        it.copy(
                                            status = PeerSeatStatus.CONNECTED,
                                            friendCode = remoteCode ?: it.friendCode,
                                            errorMessage = null
                                        )
                                    }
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
            lanSockets.release(socket)
            if (!isActive) return@launch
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
                if (!managerJob.isActive) return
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
                if (!managerJob.isActive) return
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

    /**
     * Disconnects a Guest seat during an active or resumed match while preserving their
     * persistent `friendCode` and seat assignment so they can reconnect into the exact same match.
     */
    fun disconnectHostGuestSeatPreservingIdentity(seatPlayerId: String) {
        closeHostSeat(seatPlayerId)
        val preservedCode = seatToFriendCode[seatPlayerId]
            ?: _hostSeats.value.firstOrNull { it.seatPlayerId == seatPlayerId }?.friendCode
        remotePresentGuestSeats.remove(seatPlayerId)
        guestPresenceLeaseMs.remove(seatPlayerId)
        if (!preservedCode.isNullOrBlank()) {
            closeLanSocketsForFriendCode(preservedCode)
        }
        _hostSeats.update { seats ->
            seats.map { seat ->
                if (seat.seatPlayerId == seatPlayerId) {
                    seat.copy(
                        friendCode = seat.friendCode ?: preservedCode,
                        status = PeerSeatStatus.DISCONNECTED,
                        transportType = PeerTransportType.NONE,
                        errorMessage = null
                    )
                } else {
                    seat
                }
            }
        }
        refreshTransportLabel()
        recomputeHostPresentPlayerIdsAndBroadcast()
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

    // This runs only when the owning ViewModel is destroyed. Backgrounding and leaving
    // a room must keep friend discovery and the ability to reconnect alive.
    private val shutdownJob = CoroutineScope(Dispatchers.IO).launch(start = CoroutineStart.LAZY) {
        mqttSignalClient.close()
        lanSockets.close()
        okHttpClient.dispatcher.cancelAll()
        managerJob.join()

        // No worker may use the factory after disposal. Stop peer callbacks first.
        val peers = hostPeerConnections.values.toList() + listOfNotNull(guestPeerConnection)
        peers.forEach { runCatching { it.close() } }
        val channels = hostDataChannels.values.toList() + listOfNotNull(guestDataChannel)
        channels.forEach { channel ->
            runCatching { channel.unregisterObserver() }
            runCatching { channel.close() }
            runCatching { channel.dispose() }
        }
        peers.forEach { runCatching { it.dispose() } }
        hostPeerConnections.clear()
        hostDataChannels.clear()
        guestPeerConnection = null
        guestDataChannel = null
        runCatching { peerConnectionFactory?.dispose() }
        peerConnectionFactory = null
        okHttpClient.connectionPool.evictAll()
        okHttpClient.dispatcher.executorService.shutdown()
    }

    internal fun shutdown(): Job {
        managerJob.cancel()
        shutdownJob.start()
        return shutdownJob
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
        subscribedRoomTopic?.let { mqttSignalClient.unsubscribe(it) }
        subscribedRoomTopic = null
        activeRoomId = null
        stopWaitingResumeRetryLoop()
        stopHostResumePresenceLoop()
        activeResumedMatchId = null
        activeResumedStateVersion = 0L
        activeResumedTurnNumber = 0
        activeResumedLastUpdatedMs = 0L
        liveHostedMatchId = null
        liveHostedStateVersion = 0L
        liveHostedTurnNumber = 0
        liveHostedLastUpdatedMs = 0L
        liveHostedIsInMatch = false
        _waitingToJoinResumedMatchId.value = null
        connectedHostFriendCode = null
        connectedHostSeatPlayerId = "player_1"
        _role.value = MultiplayerRole.SOLO
        _localSeatPlayerId.value = "player_1"
        _guestStatus.value = PeerSeatStatus.IDLE
        _guestAnswerCode.value = null
        _guestError.value = null
        refreshTransportLabel()
    }

    private fun inboxTopic(friendCode: String): String =
        "omnislate/v1/fc/${friendCode.lowercase()}/inbox"

    private fun friendRequestMailboxTopic(targetCode: String, senderCode: String): String =
        "omnislate/v1/fc/${targetCode.lowercase()}/fr/${senderCode.lowercase()}"

    private fun friendRequestWildcardTopic(friendCode: String): String =
        "omnislate/v1/fc/${friendCode.lowercase()}/fr/+"

    private fun roomTopic(roomId: String): String =
        "omnislate/v1/rm/${roomId.lowercase()}"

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
        private const val MAX_SIGNAL_CHUNK_CHARS = 48_000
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
