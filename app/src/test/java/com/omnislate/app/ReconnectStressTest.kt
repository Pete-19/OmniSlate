package com.omnislate.app

import com.omnislate.app.data.network.NetworkEnvelope
import com.omnislate.app.data.network.NetworkEnvelopeCodec
import com.omnislate.app.data.network.SnapshotDisposition
import com.omnislate.app.data.network.disposition
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameAction
import com.omnislate.app.game.model.GameReducer
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.MatchState
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.ui.session.HostActionReceipts
import com.omnislate.app.ui.session.PendingGuestActions
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class ReconnectStressTest {
    private fun board(seats: Int): MatchState {
        val players = (1..seats).map { PlayerState("p$it", "Seat $it") }
        return MatchState(
            matchId = "table", players = players, activePlayerId = "p1", isMultiplayerMatch = true,
            cards = players.map { player ->
                CardInstance("card-${player.playerId}", "sample", "Relic", typeLine = "Artifact",
                    ownerId = player.playerId, controllerId = player.playerId, zone = GameZone.LIBRARY)
            }
        )
    }

    private inline fun <reified T : NetworkEnvelope> wire(packet: T): T =
        NetworkEnvelopeCodec.decodeFromBytes(NetworkEnvelopeCodec.encodeToGzipBytes(packet), true) as T

    @Test
    fun rejectedMoveSettlesWithoutReplacingTheBoardOrReplayingAnUndo() {
        val state = board(2)
        val receipts = HostActionReceipts()
        val guest = PendingGuestActions()
        val invalid = GameAction.UpdateLife("p1", -8)
        guest.enqueue("invalid", invalid)
        guest.enqueue("valid", GameAction.UpdateLife("p2", 3))
        assertFalse(receipts.shouldApply(state, "p2", "invalid", invalid))
        val reply = wire(NetworkEnvelope.StateSnapshot(state, 19, receipts.latest()))
        assertEquals(SnapshotDisposition.RECEIPT_ONLY, reply.disposition("table", 19))
        assertEquals(SnapshotDisposition.IGNORE, reply.copy(clearPendingActions = true).disposition("table", 19))
        assertEquals(SnapshotDisposition.IGNORE, reply.disposition("table", 20))
        assertEquals(SnapshotDisposition.REPLACE, reply.disposition("table", 18))
        assertTrue(guest.acknowledge(reply.lastAckedClientActionIds["p2"]))
        assertFalse(guest.acknowledge(reply.lastAckedClientActionIds["p2"]))
        assertEquals(listOf(40, 43), guest.replay(state).players.map { it.life })
        assertEquals("valid", guest.next?.clientActionId)
    }

    @Test
    fun busySeatCannotEvictAnotherPeersUnconfirmedMove() {
        val receipts = HostActionReceipts()
        val state = board(4)
        receipts.record("p2", "same")
        val move = GameAction.UpdateLife("p3", 1)
        assertTrue(receipts.shouldApply(state, "p3", "same", move))
        repeat(500) { receipts.record("p3", "move-$it") }
        assertFalse(receipts.shouldApply(state, "p2", "same", GameAction.UpdateLife("p2", 1)))
        assertEquals("same", receipts.latest()["p2"])
        receipts.clear()
        assertTrue(receipts.latest().isEmpty())
    }

    @Test
    fun droppedRequestsLostRepliesAndDelayedRetriesConvergeForTwoThroughFourSeats() {
        for (seats in 2..4) {
            val random = Random(seats)
            var host = board(seats)
            val receipts = HostActionReceipts()
            val guests = host.players.drop(1).associate { it.playerId to PendingGuestActions() }
            var seq = 1L
            var drops = 0
            val delayed = mutableListOf<NetworkEnvelope.ActionRequest>()
            repeat(12) { burst ->
                for ((seat, guest) in guests) {
                    repeat(12) { tap ->
                        val move = when {
                            burst == 0 && tap == 0 -> GameAction.DrawCard(seat)
                            tap == 1 -> GameAction.MoveCard("card-$seat",
                                if (burst % 2 == 0) GameZone.BATTLEFIELD else GameZone.HAND)
                            else -> GameAction.UpdateLife(seat, 1)
                        }
                        assertTrue(guest.enqueue("$burst-$tap", move))
                    }
                }
                var attempts = 0
                while (guests.values.any { it.next != null }) {
                    assertTrue("Retry storm", ++attempts < 300)
                    for ((seat, guest) in guests.entries.shuffled(random)) {
                        val head = guest.next ?: continue
                        val packet = wire(NetworkEnvelope.ActionRequest(seat, head.action, head.clientActionId))
                        if (random.nextInt(4) == 0) { drops++; continue }
                        if (receipts.shouldApply(host, seat, packet.clientActionId, packet.action)) {
                            host = GameReducer.reduce(host, packet.action)
                            receipts.record(seat, packet.clientActionId)
                            delayed.add(packet)
                            seq++
                        }
                        if (random.nextInt(3) == 0) { drops++; continue }
                        val reply = wire(NetworkEnvelope.StateSnapshot(host, seq, receipts.latest()))
                        assertTrue(guest.acknowledge(reply.lastAckedClientActionIds[seat]))
                        val stale = delayed.random(random)
                        assertFalse(receipts.shouldApply(host, stale.senderPlayerId, stale.clientActionId, stale.action))
                        assertFalse(guest.acknowledge(head.clientActionId))
                    }
                }
                delayed.clear()
                val sync = wire(NetworkEnvelope.StateSnapshot(host, seq, receipts.latest()))
                for ((seat, guest) in guests) {
                    assertEquals(host, guest.replay(sync.matchState))
                    assertEquals(40 + 10 * (burst + 1) + burst, host.players.single { it.playerId == seat }.life)
                    assertEquals(if (burst % 2 == 0) GameZone.BATTLEFIELD else GameZone.HAND,
                        host.cards.single { it.ownerId == seat }.zone)
                }
            }
            assertTrue(drops > 0)
            assertEquals(1L + (seats - 1) * 144, seq)
        }
    }
}
