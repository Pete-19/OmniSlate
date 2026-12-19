package com.omnislate.app

import android.net.ConnectivityManager
import androidx.test.platform.app.InstrumentationRegistry
import com.omnislate.app.data.network.LobbyRoomState
import com.omnislate.app.data.network.NetworkEnvelope
import com.omnislate.app.data.network.PeerSeatStatus
import com.omnislate.app.data.network.WebRtcMultiplayerManager
import com.omnislate.app.game.model.GameAction
import com.omnislate.app.game.model.GameReducer
import com.omnislate.app.game.model.MatchState
import com.omnislate.app.game.model.PlayerState
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Two native WebRTC endpoints. Manual signaling, no friend identity, STUN or TURN. */
class PeerSessionTest {
    private val requests = Channel<Triple<String, GameAction, String?>>(Channel.UNLIMITED)
    private val rooms = Channel<LobbyRoomState>(Channel.UNLIMITED)
    private val applied = Channel<NetworkEnvelope.AppliedAction>(Channel.UNLIMITED)

    private fun endpoint(snapshots: Channel<MatchState>? = null) = WebRtcMultiplayerManager(
        context = InstrumentationRegistry.getInstrumentation().targetContext,
        onFriendDiscoveredOrUpdated = { _, _, _ -> },
        onHostReceivedActionRequest = { sender, move, id -> requests.trySend(Triple(sender, move, id)) },
        onHostPeerConnected = {},
        onGuestConnectedToHost = {},
        onGuestReceivedRoomSnapshot = { room, _, _ -> rooms.trySend(room) },
        onGuestReceivedStateSnapshot = { match, _, _, _ -> snapshots?.trySend(match) },
        onGuestReceivedAppliedAction = { applied.trySend(it) },
        iceServerOverride = emptyList()
    )

    private suspend fun connect(host: WebRtcMultiplayerManager, guest: WebRtcMultiplayerManager, seat: String) {
        guest.startGuestSession()
        val previousOffer = host.hostSeats.value.first().offerCode
        host.generateHostOfferForSeat(seat)
        val offer = host.hostSeats.first {
            val code = it.first().offerCode
            code != null && code != previousOffer
        }.first().offerCode!!
        guest.acceptHostOfferAndGenerateAnswer(offer)
        host.acceptGuestAnswerForSeat(seat, guest.guestAnswerCode.filterNotNull().first())
        guest.guestStatus.first { it == PeerSeatStatus.CONNECTED }
        host.hostSeats.first { it.first().status == PeerSeatStatus.CONNECTED }
        assertEquals(seat, guest.localSeatPlayerId.value)
    }

    private suspend fun stop(peer: WebRtcMultiplayerManager) {
        val shutdown = peer.shutdown()
        assertSame(shutdown, peer.shutdown())
        withTimeout(10_000) { shutdown.join() }
        assertFalse(shutdown.isCancelled)
    }

    @Test fun manualLobbyActionAndSeatReconnect() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val network = context.getSystemService(ConnectivityManager::class.java)
        assumeTrue("Local WebRTC needs an active network interface for ICE", network?.activeNetwork != null)
        val initial = Channel<MatchState>(Channel.UNLIMITED)
        val rejoined = Channel<MatchState>(Channel.UNLIMITED)
        val host = endpoint()
        val guest = endpoint(initial)
        val returning = endpoint(rejoined)
        try {
            val room = LobbyRoomState(roomId = "local_test", startingLife = 20)
            host.startHostSession(explicitRoomId = room.roomId)
            val seat = host.hostSeats.value.first().seatPlayerId
            withTimeout(25_000) { connect(host, guest, seat) }
            host.broadcastRoomStateSnapshot(room)
            assertEquals(room, withTimeout(5_000) { rooms.receive() })

            val match = MatchState("local_match", listOf(
                PlayerState("player_1", "Host", life = 20), PlayerState(seat, "Guest", life = 20)
            ), "player_1", cards = emptyList(), hostPlayerId = "player_1", isMultiplayerMatch = true, elapsedMatchSeconds = 10)
            host.broadcastStateSnapshot(match)
            val received = withTimeout(5_000) { initial.receive() }
            assertEquals(match.matchId, received.matchId)
            val action = GameAction.UpdateLife(seat, -3)
            guest.sendActionRequestToHost(action, "life-1")
            val (actor, move, id) = withTimeout(5_000) { requests.receive() }
            assertEquals(Triple(seat, action, "life-1"), Triple(actor, move, id))
            val updated = GameReducer.reduce(match, move).copy(elapsedMatchSeconds = 15)
            host.broadcastAppliedAction(match.matchId, actor, move, id, updated.elapsedMatchSeconds)
            val result = withTimeout(5_000) { applied.receive() }
            assertEquals(id, result.clientActionId)
            assertEquals(17, GameReducer.reduce(received, result.action).playerById(seat)?.life)

            host.disconnectHostGuestSeatPreservingIdentity(seat)
            stop(guest)
            withTimeout(25_000) { connect(host, returning, seat) }
            host.broadcastStateSnapshot(updated, targetSeatIdOnly = seat)
            val resumed = withTimeout(5_000) { rejoined.receive() }
            assertEquals(updated.matchId, resumed.matchId)
            assertEquals(17, resumed.playerById(seat)?.life)
            assertEquals(15L, resumed.elapsedMatchSeconds)
        } finally {
            stop(guest)
            stop(returning)
            stop(host)
        }
    }
}
