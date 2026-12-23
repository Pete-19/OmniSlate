package com.omnislate.app.data.network

import kotlinx.serialization.Serializable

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
