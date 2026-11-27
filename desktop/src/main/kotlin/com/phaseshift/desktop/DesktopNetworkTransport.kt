package com.phaseshift.desktop

import com.phaseshift.app.data.network.IceCandidateDto
import com.phaseshift.app.data.network.LobbyRoomState
import com.phaseshift.app.data.network.NetworkEnvelope
import com.phaseshift.app.data.network.NetworkEnvelopeCodec
import com.phaseshift.app.data.persistence.FriendsRepository
import com.phaseshift.app.game.model.GameAction
import com.phaseshift.app.game.model.MatchState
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
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

enum class DesktopRole {
    SOLO,
    HOST,
    GUEST
}

enum class DesktopSeatStatus(val label: String) {
    IDLE("Open Seat"),
    INVITING("Inviting..."),
    CONNECTED("Connected"),
    DISCONNECTED("Disconnected")
}

data class DesktopPeerSeat(
    val seatPlayerId: String,
    val seatName: String,
    val friendCode: String? = null,
    val status: DesktopSeatStatus = DesktopSeatStatus.IDLE,
    val transportLabel: String = ""
)

data class DesktopOnlineFriend(
    val friendCode: String,
    val displayName: String,
    val isOnline: Boolean = true,
    val isSameWifiLan: Boolean = false,
    val lanIp: String? = null,
    val lanTcpPort: Int? = null,
    val lastSeenMs: Long = System.currentTimeMillis()
)

@Serializable
data class DesktopIncomingInvite(
    val inviteId: String,
    val hostFriendCode: String,
    val hostDisplayName: String,
    val roomId: String,
    val assignedSeatPlayerId: String,
    val hostLanIp: String? = null,
    val hostLanPort: Int? = null,
    val hostSeatPlayerId: String = "player_1",
    val resumedMatchId: String? = null
)

@Serializable
private data class WireSignalPacket(
    val packetId: String,
    val type: String,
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
    val resumedLastUpdatedMs: Long = 0L
)

/**
 * Pure-JVM LAN (UDP 45454 + TCP) + ntfy.sh WebSocket/Relay transport.
 * Byte-for-byte wire-compatible with Android's WebRtcMultiplayerManager so
 * Desktop and Android devices can cross-play over Wi-Fi LAN or Internet Relay.
 */
class DesktopNetworkTransport(
    private val onFriendDiscovered: (friendCode: String, displayName: String, lanIp: String?) -> Unit,
    private val onFriendRequestReceived: (friendCode: String, displayName: String, lanIp: String?) -> Unit,
    private val onFriendRequestAccepted: (friendCode: String, displayName: String, lanIp: String?) -> Unit,
    private val onFriendRequestDenied: (friendCode: String) -> Unit,
    private val onHostPeerConnected: (seatPlayerId: String) -> Unit,
    private val onHostReceivedActionRequest: (senderPlayerId: String, action: GameAction, clientActionId: String?) -> Unit,
    private val onHostReceivedUndoRequest: (senderPlayerId: String) -> Unit,
    private val onHostReceivedGuestRoomUpdate: (senderPlayerId: String, senderFriendCode: String?, update: NetworkEnvelope.GuestRoomUpdate) -> Unit,
    private val onGuestConnectedToHost: (assignedSeatPlayerId: String) -> Unit,
    private val onGuestReceivedStateSnapshot: (MatchState, undoDepth: Int, clearPending: Boolean) -> Unit,
    private val onGuestReceivedAppliedAction: (NetworkEnvelope.AppliedAction) -> Unit,
    private val onGuestReceivedRoomSnapshot: (roomState: LobbyRoomState, returnToRoomScreen: Boolean, roomClosed: Boolean) -> Unit,
    private val onPeerElapsedTimeSynced: (Long) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val okHttp = OkHttpClient.Builder()
        .pingInterval(15, TimeUnit.SECONDS)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private val _localFriendCode = MutableStateFlow("")
    val localFriendCode: StateFlow<String> = _localFriendCode.asStateFlow()

    private val _localDisplayName = MutableStateFlow("Desktop Player")

    private val _role = MutableStateFlow(DesktopRole.SOLO)
    val role: StateFlow<DesktopRole> = _role.asStateFlow()

    private val _localSeatPlayerId = MutableStateFlow("player_1")
    val localSeatPlayerId: StateFlow<String> = _localSeatPlayerId.asStateFlow()

    private val _hostSeats = MutableStateFlow(
        listOf(DesktopPeerSeat(seatPlayerId = "opponent_1", seatName = "Seat 2 (Friend 1)"))
    )
    val hostSeats: StateFlow<List<DesktopPeerSeat>> = _hostSeats.asStateFlow()

    private val _onlineFriends = MutableStateFlow<Map<String, DesktopOnlineFriend>>(emptyMap())
    val onlineFriends: StateFlow<Map<String, DesktopOnlineFriend>> = _onlineFriends.asStateFlow()

    private val _incomingInvite = MutableStateFlow<DesktopIncomingInvite?>(null)
    val incomingInvite: StateFlow<DesktopIncomingInvite?> = _incomingInvite.asStateFlow()

    private val _transportLabel = MutableStateFlow("Offline / Solo")
    val transportLabel: StateFlow<String> = _transportLabel.asStateFlow()

    private var inboxWebSocket: WebSocket? = null
    private var roomWebSocket: WebSocket? = null
    private var activeRoomId: String? = null
    private var connectedHostFriendCode: String? = null
    @Volatile private var connectedHostSeatId: String = "player_1"
    @Volatile private var localMatchElapsedSeconds: Long = 0L

    private var lanServerSocket: ServerSocket? = null
    private var lanServerPort: Int = 0
    private var lanDiscoveryJob: Job? = null
    private var maintenanceJob: Job? = null

    private val activeLanWriters = ConcurrentHashMap<String, PrintWriter>()
    private val lanWriterFriendCodes = ConcurrentHashMap<String, String>()
    private val lanWriterSeatIds = ConcurrentHashMap<String, String>()
    private val seatToFriendCode = ConcurrentHashMap<String, String>()

    private val processedPacketIds = ConcurrentHashMap.newKeySet<String>()
    private val processedEnvelopeIds = ConcurrentHashMap.newKeySet<String>()
    private val chunkBuffers = ConcurrentHashMap<String, ConcurrentHashMap<Int, String>>()

    private var seqCounter = 0L
    private val seqLock = Any()

    fun updateLocalMatchElapsedSeconds(seconds: Long) {
        localMatchElapsedSeconds = seconds
    }

    fun startPresence(friendCode: String, displayName: String) {
        val cleanCode = FriendsRepository.normalizeFriendCode(friendCode)
        val changed = _localFriendCode.value != cleanCode
        _localFriendCode.value = cleanCode
        _localDisplayName.value = displayName.trim().ifEmpty { "Desktop Player" }
        if (cleanCode.isEmpty()) return

        startLanServicesIfNeeded()
        if (changed || inboxWebSocket == null) {
            connectInboxWebSocket(cleanCode)
        }
        sendLanPresenceBroadcast()
        startMaintenanceLoopIfNeeded()
    }

    fun scanFriendsOnline(friendCodes: List<String>) {
        val myCode = _localFriendCode.value
        if (myCode.isEmpty()) return
        sendLanPresenceBroadcast()
        val myIp = getLocalIpv4Address()
        friendCodes.forEach { raw ->
            val target = FriendsRepository.normalizeFriendCode(raw)
            if (target.isNotEmpty() && target != myCode) {
                postPacketToFriend(
                    target,
                    WireSignalPacket(
                        packetId = UUID.randomUUID().toString(),
                        type = "HELLO",
                        senderCode = myCode,
                        senderName = _localDisplayName.value,
                        targetCode = target,
                        lanIp = myIp,
                        lanPort = lanServerPort.takeIf { it > 0 }
                    )
                )
            }
        }
    }

    fun sendFriendRequest(targetCode: String) {
        val clean = FriendsRepository.normalizeFriendCode(targetCode)
        if (clean.isEmpty() || clean == _localFriendCode.value) return
        postPacketToFriend(
            clean,
            WireSignalPacket(
                packetId = UUID.randomUUID().toString(),
                type = "FRIEND_REQUEST",
                senderCode = _localFriendCode.value,
                senderName = _localDisplayName.value,
                targetCode = clean,
                lanIp = getLocalIpv4Address(),
                lanPort = lanServerPort.takeIf { it > 0 }
            )
        )
    }

    fun sendFriendAccept(targetCode: String) {
        val clean = FriendsRepository.normalizeFriendCode(targetCode)
        if (clean.isEmpty()) return
        postPacketToFriend(
            clean,
            WireSignalPacket(
                packetId = UUID.randomUUID().toString(),
                type = "FRIEND_ACCEPT",
                senderCode = _localFriendCode.value,
                senderName = _localDisplayName.value,
                targetCode = clean,
                lanIp = getLocalIpv4Address(),
                lanPort = lanServerPort.takeIf { it > 0 }
            )
        )
    }

    fun sendFriendDeny(targetCode: String) {
        val clean = FriendsRepository.normalizeFriendCode(targetCode)
        if (clean.isEmpty()) return
        postPacketToFriend(
            clean,
            WireSignalPacket(
                packetId = UUID.randomUUID().toString(),
                type = "FRIEND_DENY",
                senderCode = _localFriendCode.value,
                senderName = _localDisplayName.value,
                targetCode = clean
            )
        )
    }

    fun prepareHostRoom(hostSeatId: String = "player_1"): String {
        _role.value = DesktopRole.HOST
        _localSeatPlayerId.value = hostSeatId
        val roomId = activeRoomId ?: "rm_${_localFriendCode.value.lowercase()}_${UUID.randomUUID().toString().take(6)}"
        activeRoomId = roomId
        joinRoomWebSocket(roomId)
        startLanServicesIfNeeded()
        if (_hostSeats.value.isEmpty()) {
            _hostSeats.value = listOf(DesktopPeerSeat("opponent_1", "Seat 2 (Friend 1)"))
        }
        refreshTransportLabel()
        return roomId
    }

    fun addGuestSeat(): DesktopPeerSeat? {
        val current = _hostSeats.value
        if (current.size >= MAX_GUEST_SEATS) return null
        val used = current.map { it.seatPlayerId }.toSet() + _localSeatPlayerId.value
        val candidateId = listOf("opponent_1", "opponent_2", "opponent_3", "player_1").firstOrNull { it !in used }
            ?: return null
        val seatNum = current.size + 2
        val added = DesktopPeerSeat(seatPlayerId = candidateId, seatName = "Seat $seatNum (Friend ${seatNum - 1})")
        _hostSeats.value = current + added
        return added
    }

    fun inviteFriendToHostRoom(friendCode: String) {
        val clean = FriendsRepository.normalizeFriendCode(friendCode)
        if (clean.isEmpty()) return
        val roomId = prepareHostRoom(_localSeatPlayerId.value)

        // Reuse existing seat for this friend, or pick an open seat, or add one
        val existingSeat = _hostSeats.value.firstOrNull { it.friendCode.equals(clean, ignoreCase = true) }
        val targetSeat = existingSeat
            ?: _hostSeats.value.firstOrNull { it.status == DesktopSeatStatus.IDLE && it.friendCode == null }
            ?: addGuestSeat()
            ?: _hostSeats.value.first()

        seatToFriendCode[targetSeat.seatPlayerId] = clean
        updateHostSeat(targetSeat.seatPlayerId) {
            it.copy(friendCode = clean, status = DesktopSeatStatus.INVITING)
        }

        // Direct LAN TCP if friend is on same Wi-Fi
        val online = _onlineFriends.value[clean]
        if (online?.lanIp != null && (online.lanTcpPort ?: 0) > 0) {
            connectLanSocket(
                ip = online.lanIp,
                port = online.lanTcpPort!!,
                peerFriendCode = clean,
                seatPlayerId = targetSeat.seatPlayerId,
                asHost = true
            )
        }

        // Send INVITE over ntfy.sh (Android & Desktop both listen for this!)
        postPacketToFriend(
            clean,
            WireSignalPacket(
                packetId = UUID.randomUUID().toString(),
                type = "INVITE",
                senderCode = _localFriendCode.value,
                senderName = _localDisplayName.value,
                targetCode = clean,
                seatPlayerId = targetSeat.seatPlayerId,
                roomId = roomId,
                lanIp = getLocalIpv4Address(),
                lanPort = lanServerPort.takeIf { it > 0 },
                hostSeatPlayerId = _localSeatPlayerId.value
            )
        )
        refreshTransportLabel()
    }

    fun acceptIncomingInvite(invite: DesktopIncomingInvite) {
        _incomingInvite.value = null
        _role.value = DesktopRole.GUEST
        _localSeatPlayerId.value = invite.assignedSeatPlayerId
        connectedHostFriendCode = FriendsRepository.normalizeFriendCode(invite.hostFriendCode)
        connectedHostSeatId = invite.hostSeatPlayerId
        activeRoomId = invite.roomId
        joinRoomWebSocket(invite.roomId)
        startLanServicesIfNeeded()

        // 1. Connect over LAN TCP if Host advertised a LAN IP on same Wi-Fi
        if (!invite.hostLanIp.isNullOrBlank() && (invite.hostLanPort ?: 0) > 0) {
            connectLanSocket(
                ip = invite.hostLanIp,
                port = invite.hostLanPort!!,
                peerFriendCode = invite.hostFriendCode,
                seatPlayerId = invite.assignedSeatPlayerId,
                asHost = false
            )
        }

        // 2. Send AUTO_ANSWER (null SDP) over ntfy.sh so Android/Desktop Host immediately marks us CONNECTED via LAN/Relay
        postPacketToFriend(
            invite.hostFriendCode,
            WireSignalPacket(
                packetId = UUID.randomUUID().toString(),
                type = "AUTO_ANSWER",
                senderCode = _localFriendCode.value,
                senderName = _localDisplayName.value,
                targetCode = invite.hostFriendCode,
                seatPlayerId = invite.assignedSeatPlayerId,
                roomId = invite.roomId,
                signalingCode = null,
                lanIp = getLocalIpv4Address(),
                lanPort = lanServerPort.takeIf { it > 0 }
            )
        )

        refreshTransportLabel()
        onGuestConnectedToHost(invite.assignedSeatPlayerId)
    }

    fun dismissIncomingInvite() {
        _incomingInvite.value = null
    }

    fun broadcastRoomStateSnapshot(
        roomState: LobbyRoomState,
        returnToRoomScreen: Boolean = false,
        roomClosed: Boolean = false
    ) {
        if (_role.value != DesktopRole.HOST) return
        val seq = synchronized(seqLock) { ++seqCounter }
        val env = NetworkEnvelope.RoomStateSnapshot(
            roomState = roomState,
            seq = seq,
            returnToRoomScreen = returnToRoomScreen,
            roomClosed = roomClosed
        )
        broadcastEnvelopeFromHost(env, forceRelay = true)
    }

    fun broadcastStateSnapshot(
        matchState: MatchState,
        undoDepth: Int = 0,
        clearPendingActions: Boolean = false
    ) {
        if (_role.value != DesktopRole.HOST) return
        val seq = synchronized(seqLock) { ++seqCounter }
        val env = NetworkEnvelope.StateSnapshot(
            matchState = matchState.copy(elapsedMatchSeconds = localMatchElapsedSeconds),
            seq = seq,
            undoDepth = undoDepth,
            clearPendingActions = clearPendingActions
        )
        broadcastEnvelopeFromHost(env, forceRelay = false)
    }

    fun broadcastAppliedAction(
        matchId: String,
        actorPlayerId: String,
        action: GameAction,
        clientActionId: String? = null,
        undoDepth: Int = 0
    ) {
        if (_role.value != DesktopRole.HOST) return
        val seq = synchronized(seqLock) { ++seqCounter }
        val env = NetworkEnvelope.AppliedAction(
            matchId = matchId,
            seq = seq,
            actorPlayerId = actorPlayerId,
            action = action,
            clientActionId = clientActionId,
            elapsedMatchSeconds = localMatchElapsedSeconds,
            undoDepth = undoDepth
        )
        broadcastEnvelopeFromHost(env, forceRelay = false)
    }

    fun sendActionRequestToHost(action: GameAction, clientActionId: String? = null) {
        if (_role.value != DesktopRole.GUEST) return
        val env = NetworkEnvelope.ActionRequest(
            senderPlayerId = _localSeatPlayerId.value,
            action = action,
            clientActionId = clientActionId
        )
        sendEnvelopeFromGuest(env, forceRelay = false)
    }

    fun sendUndoRequestToHost() {
        if (_role.value != DesktopRole.GUEST) return
        val env = NetworkEnvelope.UndoRequest(senderPlayerId = _localSeatPlayerId.value)
        sendEnvelopeFromGuest(env, forceRelay = true)
    }

    fun sendGuestRoomUpdateToHost(update: NetworkEnvelope.GuestRoomUpdate) {
        if (_role.value != DesktopRole.GUEST) return
        sendEnvelopeFromGuest(update, forceRelay = true)
    }

    fun sendPresenceHeartbeatToHost(isOnTabletop: Boolean) {
        if (_role.value != DesktopRole.GUEST) return
        val env = NetworkEnvelope.PeerPresenceUpdate(
            senderPlayerId = _localSeatPlayerId.value,
            isPresentAtTable = isOnTabletop,
            elapsedMatchSeconds = localMatchElapsedSeconds
        )
        sendEnvelopeFromGuest(env, forceRelay = false)
    }

    fun disconnectAndResetToSolo() {
        activeLanWriters.values.forEach { runCatching { it.close() } }
        activeLanWriters.clear()
        lanWriterFriendCodes.clear()
        lanWriterSeatIds.clear()
        seatToFriendCode.clear()
        roomWebSocket?.close(1000, "Reset")
        roomWebSocket = null
        activeRoomId = null
        connectedHostFriendCode = null
        connectedHostSeatId = "player_1"
        _role.value = DesktopRole.SOLO
        _localSeatPlayerId.value = "player_1"
        _hostSeats.value = listOf(DesktopPeerSeat("opponent_1", "Seat 2 (Friend 1)"))
        refreshTransportLabel()
    }

    fun shutdown() {
        disconnectAndResetToSolo()
        maintenanceJob?.cancel()
        lanDiscoveryJob?.cancel()
        runCatching { lanServerSocket?.close() }
        inboxWebSocket?.close(1000, "Shutdown")
    }

    private fun broadcastEnvelopeFromHost(envelope: NetworkEnvelope, forceRelay: Boolean) {
        val b64 = NetworkEnvelopeCodec.encodeToBase64Gzip(envelope)
        val sentLanCodes = sendLineOverLan("ENV:$b64")
        val connectedFriendCodes = _hostSeats.value
            .filter { it.status == DesktopSeatStatus.CONNECTED && !it.friendCode.isNullOrBlank() }
            .mapNotNull { it.friendCode }
        val needsRelay = forceRelay || connectedFriendCodes.any { code ->
            sentLanCodes.none { it.equals(code, ignoreCase = true) }
        }
        if (needsRelay) {
            val packet = WireSignalPacket(
                packetId = envelope.envelopeId,
                type = "ENVELOPE",
                senderCode = _localFriendCode.value,
                senderName = _localDisplayName.value,
                roomId = activeRoomId,
                envelopeBase64 = b64
            )
            val room = activeRoomId
            if (!room.isNullOrBlank()) {
                postPacketChunked(roomTopic(room), packet)
            } else {
                connectedFriendCodes.forEach { code ->
                    postPacketToFriend(code, packet.copy(targetCode = code))
                }
            }
        }
    }

    private fun sendEnvelopeFromGuest(envelope: NetworkEnvelope, forceRelay: Boolean) {
        val b64 = NetworkEnvelopeCodec.encodeToBase64Gzip(envelope)
        val sentLan = sendLineOverLan("ENV:$b64").isNotEmpty()
        val hostCode = connectedHostFriendCode
        if ((!sentLan || forceRelay) && !hostCode.isNullOrBlank()) {
            postPacketToFriend(
                hostCode,
                WireSignalPacket(
                    packetId = envelope.envelopeId,
                    type = "ENVELOPE",
                    senderCode = _localFriendCode.value,
                    senderName = _localDisplayName.value,
                    targetCode = hostCode,
                    seatPlayerId = _localSeatPlayerId.value,
                    roomId = activeRoomId,
                    envelopeBase64 = b64
                )
            )
        }
    }

    private fun sendLineOverLan(line: String): Set<String> {
        val reached = mutableSetOf<String>()
        val deadKeys = mutableListOf<String>()
        for ((key, writer) in activeLanWriters) {
            try {
                writer.println(line)
                writer.flush()
                if (writer.checkError()) {
                    deadKeys.add(key)
                } else {
                    lanWriterFriendCodes[key]?.let { reached.add(it) }
                }
            } catch (_: Throwable) {
                deadKeys.add(key)
            }
        }
        deadKeys.forEach {
            activeLanWriters.remove(it)
            lanWriterFriendCodes.remove(it)
            lanWriterSeatIds.remove(it)
        }
        return reached
    }

    private fun connectInboxWebSocket(friendCode: String) {
        inboxWebSocket?.close(1000, "Reconnect")
        val req = Request.Builder().url("wss://ntfy.sh/${inboxTopic(friendCode)}/ws").build()
        inboxWebSocket = okHttp.newWebSocket(req, createNtfySocketListener(isRoom = false))
    }

    private fun joinRoomWebSocket(roomId: String) {
        roomWebSocket?.close(1000, "Switch room")
        val req = Request.Builder().url("wss://ntfy.sh/${roomTopic(roomId)}/ws").build()
        roomWebSocket = okHttp.newWebSocket(req, createNtfySocketListener(isRoom = true))
    }

    private fun createNtfySocketListener(isRoom: Boolean) = object : WebSocketListener() {
        override fun onMessage(webSocket: WebSocket, text: String) {
            scope.launch {
                val obj = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return@launch
                if (obj["event"]?.jsonPrimitive?.content != "message") return@launch
                val body = obj["message"]?.jsonPrimitive?.content ?: return@launch
                val packet = runCatching { json.decodeFromString(WireSignalPacket.serializer(), body) }.getOrNull()
                    ?: return@launch
                handleIncomingSignalPacket(packet)
            }
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            if (isRoom) {
                if (roomWebSocket === webSocket) roomWebSocket = null
            } else {
                if (inboxWebSocket === webSocket) inboxWebSocket = null
            }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            if (isRoom) {
                if (roomWebSocket === webSocket) roomWebSocket = null
            } else {
                if (inboxWebSocket === webSocket) inboxWebSocket = null
            }
        }
    }

    private fun handleIncomingSignalPacket(packet: WireSignalPacket) {
        if (packet.senderCode.equals(_localFriendCode.value, ignoreCase = true)) return
        if (!processedPacketIds.add(packet.packetId)) return

        if (packet.type == "CHUNK") {
            val groupId = packet.chunkGroupId ?: return
            val data = packet.chunkData ?: return
            val map = chunkBuffers.computeIfAbsent(groupId) { ConcurrentHashMap() }
            map[packet.chunkIndex] = data
            if (map.size >= packet.totalChunks) {
                chunkBuffers.remove(groupId)
                val full = (0 until packet.totalChunks).joinToString("") { map[it].orEmpty() }
                val reassembled = runCatching {
                    json.decodeFromString(WireSignalPacket.serializer(), full)
                }.getOrNull() ?: return
                handleIncomingSignalPacket(reassembled)
            }
            return
        }

        val senderCode = FriendsRepository.normalizeFriendCode(packet.senderCode)
        if (senderCode.isNotEmpty()) {
            _onlineFriends.update { cur ->
                val prev = cur[senderCode]
                cur + (senderCode to DesktopOnlineFriend(
                    friendCode = senderCode,
                    displayName = packet.senderName.ifBlank { prev?.displayName ?: senderCode },
                    isOnline = true,
                    isSameWifiLan = prev?.isSameWifiLan == true || !packet.lanIp.isNullOrBlank(),
                    lanIp = packet.lanIp ?: prev?.lanIp,
                    lanTcpPort = packet.lanPort ?: prev?.lanTcpPort,
                    lastSeenMs = System.currentTimeMillis()
                ))
            }
        }

        when (packet.type) {
            "HELLO" -> {
                onFriendDiscovered(senderCode, packet.senderName, packet.lanIp)
                postPacketToFriend(
                    senderCode,
                    WireSignalPacket(
                        packetId = UUID.randomUUID().toString(),
                        type = "HELLO_ACK",
                        senderCode = _localFriendCode.value,
                        senderName = _localDisplayName.value,
                        targetCode = senderCode,
                        lanIp = getLocalIpv4Address(),
                        lanPort = lanServerPort.takeIf { it > 0 }
                    )
                )
            }
            "HELLO_ACK" -> {
                onFriendDiscovered(senderCode, packet.senderName, packet.lanIp)
            }
            "FRIEND_REQUEST" -> onFriendRequestReceived(senderCode, packet.senderName, packet.lanIp)
            "FRIEND_ACCEPT" -> onFriendRequestAccepted(senderCode, packet.senderName, packet.lanIp)
            "FRIEND_DENY" -> onFriendRequestDenied(senderCode)
            "INVITE" -> {
                val roomId = packet.roomId ?: return
                val assignedSeat = packet.seatPlayerId ?: "opponent_1"
                _incomingInvite.value = DesktopIncomingInvite(
                    inviteId = packet.packetId,
                    hostFriendCode = senderCode,
                    hostDisplayName = packet.senderName.ifBlank { senderCode },
                    roomId = roomId,
                    assignedSeatPlayerId = assignedSeat,
                    hostLanIp = packet.lanIp,
                    hostLanPort = packet.lanPort,
                    hostSeatPlayerId = packet.hostSeatPlayerId ?: "player_1",
                    resumedMatchId = packet.resumedMatchId
                )
            }
            "AUTO_ANSWER" -> {
                if (_role.value == DesktopRole.HOST) {
                    val seatId = packet.seatPlayerId
                        ?: _hostSeats.value.firstOrNull { it.friendCode.equals(senderCode, ignoreCase = true) }?.seatPlayerId
                        ?: _hostSeats.value.firstOrNull()?.seatPlayerId
                        ?: "opponent_1"
                    seatToFriendCode[seatId] = senderCode
                    val hasLan = lanWriterFriendCodes.values.any { it.equals(senderCode, ignoreCase = true) }
                    updateHostSeat(seatId) {
                        it.copy(
                            friendCode = senderCode,
                            status = DesktopSeatStatus.CONNECTED,
                            transportLabel = if (hasLan) "Wi-Fi Direct" else "Internet Relay"
                        )
                    }
                    refreshTransportLabel()
                    onHostPeerConnected(seatId)
                }
            }
            "ENVELOPE" -> {
                val b64 = packet.envelopeBase64 ?: return
                handleRawEnvelope(b64, senderCodeHint = senderCode, seatHint = packet.seatPlayerId)
            }
        }
    }

    private fun handleRawEnvelope(base64Gzip: String, senderCodeHint: String?, seatHint: String?) {
        val envelope = runCatching { NetworkEnvelopeCodec.decodeFromBase64Gzip(base64Gzip) }.getOrNull() ?: return
        if (!processedEnvelopeIds.add(envelope.envelopeId)) return

        when (envelope) {
            is NetworkEnvelope.StateSnapshot -> {
                if (_role.value == DesktopRole.GUEST) {
                    onPeerElapsedTimeSynced(envelope.matchState.elapsedMatchSeconds)
                    onGuestReceivedStateSnapshot(envelope.matchState, envelope.undoDepth, envelope.clearPendingActions)
                }
            }
            is NetworkEnvelope.AppliedAction -> {
                if (_role.value == DesktopRole.GUEST) {
                    onPeerElapsedTimeSynced(envelope.elapsedMatchSeconds)
                    onGuestReceivedAppliedAction(envelope)
                }
            }
            is NetworkEnvelope.RoomStateSnapshot -> {
                if (_role.value == DesktopRole.GUEST) {
                    onGuestReceivedRoomSnapshot(envelope.roomState, envelope.returnToRoomScreen, envelope.roomClosed)
                }
            }
            is NetworkEnvelope.ActionRequest -> {
                if (_role.value == DesktopRole.HOST) {
                    onHostReceivedActionRequest(envelope.senderPlayerId, envelope.action, envelope.clientActionId)
                }
            }
            is NetworkEnvelope.UndoRequest -> {
                if (_role.value == DesktopRole.HOST) {
                    onHostReceivedUndoRequest(envelope.senderPlayerId)
                }
            }
            is NetworkEnvelope.GuestRoomUpdate -> {
                if (_role.value == DesktopRole.HOST) {
                    val resolvedSeat = seatHint ?: envelope.senderPlayerId
                    if (!senderCodeHint.isNullOrBlank()) {
                        seatToFriendCode[resolvedSeat] = senderCodeHint
                        val hasLan = lanWriterFriendCodes.values.any { it.equals(senderCodeHint, ignoreCase = true) }
                        updateHostSeat(resolvedSeat) {
                            it.copy(
                                friendCode = senderCodeHint,
                                status = DesktopSeatStatus.CONNECTED,
                                transportLabel = if (hasLan) "Wi-Fi Direct" else "Internet Relay"
                            )
                        }
                    }
                    onHostReceivedGuestRoomUpdate(resolvedSeat, senderCodeHint, envelope)
                }
            }
            is NetworkEnvelope.PeerPresenceUpdate -> {
                onPeerElapsedTimeSynced(envelope.elapsedMatchSeconds)
            }
            is NetworkEnvelope.SyncRequest -> {
                if (_role.value == DesktopRole.HOST) {
                    onHostPeerConnected(envelope.senderPlayerId)
                }
            }
        }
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
                        handleLanSocket(client, null, null, initiatedAsHost = false)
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
                        val dp = DatagramPacket(buf, buf.size)
                        socket.receive(dp)
                        val raw = String(dp.data, 0, dp.length, Charsets.UTF_8)
                        val parsed = runCatching {
                            json.decodeFromString(WireSignalPacket.serializer(), raw)
                        }.getOrNull() ?: continue
                        if (parsed.senderCode.equals(_localFriendCode.value, ignoreCase = true)) continue
                        val senderIp = dp.address?.hostAddress ?: parsed.lanIp
                        handleIncomingSignalPacket(parsed.copy(lanIp = senderIp))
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
                val packet = WireSignalPacket(
                    packetId = UUID.randomUUID().toString(),
                    type = "HELLO",
                    senderCode = myCode,
                    senderName = _localDisplayName.value,
                    lanIp = getLocalIpv4Address(),
                    lanPort = lanServerPort.takeIf { it > 0 }
                )
                val bytes = json.encodeToString(WireSignalPacket.serializer(), packet).toByteArray(Charsets.UTF_8)
                DatagramSocket().use { udp ->
                    udp.broadcast = true
                    udp.send(
                        DatagramPacket(bytes, bytes.size, InetAddress.getByName("255.255.255.255"), LAN_UDP_PORT)
                    )
                }
            }
        }
    }

    private fun connectLanSocket(
        ip: String,
        port: Int,
        peerFriendCode: String,
        seatPlayerId: String,
        asHost: Boolean
    ) {
        scope.launch {
            runCatching {
                val socket = Socket(ip, port).apply { tcpNoDelay = true }
                handleLanSocket(socket, peerFriendCode, seatPlayerId, initiatedAsHost = asHost)
            }
        }
    }

    private fun handleLanSocket(
        socket: Socket,
        peerFriendCodeHint: String?,
        seatPlayerIdHint: String?,
        initiatedAsHost: Boolean
    ) {
        scope.launch {
            val socketKey = "${socket.inetAddress?.hostAddress}:${socket.port}"
            var boundSeat = seatPlayerIdHint
            var boundCode = peerFriendCodeHint
            runCatching {
                val writer = PrintWriter(socket.getOutputStream(), true)
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                activeLanWriters[socketKey] = writer
                boundCode?.let { lanWriterFriendCodes[socketKey] = it }
                boundSeat?.let { lanWriterSeatIds[socketKey] = it }
                refreshTransportLabel()

                val helloSeat = boundSeat ?: _localSeatPlayerId.value
                writer.println("HELLO_LAN:${_localFriendCode.value}:$helloSeat:${if (initiatedAsHost) "HOST" else "PEER"}")
                writer.flush()

                if (initiatedAsHost && !boundSeat.isNullOrBlank()) {
                    updateHostSeat(boundSeat!!) {
                        it.copy(status = DesktopSeatStatus.CONNECTED, transportLabel = "Wi-Fi Direct")
                    }
                    onHostPeerConnected(boundSeat!!)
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
                                boundCode = remoteCode
                                lanWriterFriendCodes[socketKey] = remoteCode
                            }
                            if (remoteMode == "HOST") {
                                connectedHostFriendCode = remoteCode
                            } else if (_role.value == DesktopRole.HOST) {
                                val resolvedSeat = _hostSeats.value
                                    .firstOrNull { it.friendCode.equals(remoteCode, ignoreCase = true) }?.seatPlayerId
                                    ?: boundSeat
                                    ?: remoteSeat?.takeIf { it != _localSeatPlayerId.value }
                                    ?: _hostSeats.value.firstOrNull()?.seatPlayerId
                                    ?: "opponent_1"
                                boundSeat = resolvedSeat
                                lanWriterSeatIds[socketKey] = resolvedSeat
                                if (remoteCode != null) seatToFriendCode[resolvedSeat] = remoteCode
                                updateHostSeat(resolvedSeat) {
                                    it.copy(
                                        friendCode = remoteCode ?: it.friendCode,
                                        status = DesktopSeatStatus.CONNECTED,
                                        transportLabel = "Wi-Fi Direct"
                                    )
                                }
                                refreshTransportLabel()
                                onHostPeerConnected(resolvedSeat)
                            }
                        }
                        line.startsWith("ENV:") -> {
                            handleRawEnvelope(
                                base64Gzip = line.removePrefix("ENV:").trim(),
                                senderCodeHint = boundCode,
                                seatHint = boundSeat
                            )
                        }
                    }
                }
            }
            activeLanWriters.remove(socketKey)
            lanWriterFriendCodes.remove(socketKey)
            lanWriterSeatIds.remove(socketKey)
            runCatching { socket.close() }
            refreshTransportLabel()
        }
    }

    private fun startMaintenanceLoopIfNeeded() {
        if (maintenanceJob != null) return
        maintenanceJob = scope.launch {
            while (isActive) {
                delay(4_000L)
                val myCode = _localFriendCode.value
                if (myCode.isNotEmpty() && inboxWebSocket == null) {
                    connectInboxWebSocket(myCode)
                }
                val room = activeRoomId
                if (!room.isNullOrBlank() && roomWebSocket == null) {
                    joinRoomWebSocket(room)
                }
                sendLanPresenceBroadcast()
            }
        }
    }

    private fun postPacketToFriend(targetCode: String, packet: WireSignalPacket) {
        val clean = FriendsRepository.normalizeFriendCode(targetCode)
        if (clean.isEmpty()) return
        postPacketChunked(inboxTopic(clean), packet)
    }

    private fun postPacketChunked(topic: String, packet: WireSignalPacket) {
        scope.launch {
            runCatching {
                val fullJson = json.encodeToString(WireSignalPacket.serializer(), packet)
                if (fullJson.length <= MAX_NTFY_CHUNK_CHARS) {
                    val req = Request.Builder()
                        .url("https://ntfy.sh/$topic")
                        .post(fullJson.toRequestBody("text/plain; charset=utf-8".toMediaType()))
                        .build()
                    okHttp.newCall(req).execute().close()
                } else {
                    val chunks = fullJson.chunked(MAX_NTFY_CHUNK_CHARS)
                    val groupId = packet.packetId
                    for ((idx, piece) in chunks.withIndex()) {
                        val chunkPacket = WireSignalPacket(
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
                        val body = json.encodeToString(WireSignalPacket.serializer(), chunkPacket)
                        val req = Request.Builder()
                            .url("https://ntfy.sh/$topic")
                            .post(body.toRequestBody("text/plain; charset=utf-8".toMediaType()))
                            .build()
                        okHttp.newCall(req).execute().close()
                    }
                }
            }
        }
    }

    private fun updateHostSeat(seatId: String, transform: (DesktopPeerSeat) -> DesktopPeerSeat) {
        _hostSeats.update { list ->
            list.map { if (it.seatPlayerId == seatId) transform(it) else it }
        }
    }

    private fun refreshTransportLabel() {
        _transportLabel.value = when (_role.value) {
            DesktopRole.SOLO -> "Solo Sandbox"
            DesktopRole.HOST -> when {
                activeLanWriters.isNotEmpty() -> "Wi-Fi Direct (LAN)"
                _hostSeats.value.any { it.status == DesktopSeatStatus.CONNECTED } -> "Internet Relay (ntfy.sh)"
                else -> "Hosting Room — Waiting"
            }
            DesktopRole.GUEST -> if (activeLanWriters.isNotEmpty()) {
                "Wi-Fi Direct (LAN)"
            } else {
                "Internet Relay (ntfy.sh)"
            }
        }
    }

    private fun inboxTopic(code: String) = "arena_tabletop_fc_${code.lowercase()}"
    private fun roomTopic(roomId: String) = "arena_tabletop_rm_${roomId.lowercase()}"

    private fun getLocalIpv4Address(): String? = runCatching {
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { !it.isLoopbackAddress && it.isSiteLocalAddress }
            ?.hostAddress
    }.getOrNull()

    companion object {
        const val MAX_PLAYERS = 4
        const val MAX_GUEST_SEATS = 3
        private const val LAN_UDP_PORT = 45454
        private const val MAX_NTFY_CHUNK_CHARS = 2400
    }
}
