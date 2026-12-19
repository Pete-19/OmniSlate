package com.omnislate.app

import com.omnislate.app.game.model.GameAction
import com.omnislate.app.game.model.MatchState
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.ui.session.PendingGuestActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class PendingGuestActionsTest {
    private val pending = PendingGuestActions()
    private val snapshot = MatchState(
        matchId = "pod",
        players = listOf(PlayerState(playerId = "guest", name = "Guest", life = 40)),
        activePlayerId = "guest",
        cards = emptyList()
    )

    @Test
    fun reconnectReplaysOnlyActionsAfterTheLatestAcknowledgement() {
        pending.enqueue("a", GameAction.UpdateLife("guest", -5))
        pending.enqueue("b", GameAction.UpdateLife("guest", 2))
        pending.enqueue("c", GameAction.UpdateLife("guest", -1))
        assertEquals(false, pending.acknowledge("b"))
        assertEquals("a", pending.inFlight.value)
        pending.acknowledge("a")
        pending.acknowledge("b")
        pending.acknowledge("a")
        pending.acknowledge(null)
        assertEquals(listOf("c"), pending.snapshot().map { it.clientActionId })
        assertEquals(39, pending.replay(snapshot).players.single().life)
        assertEquals(40, snapshot.players.single().life)
        pending.clear()
        assertSame(snapshot, pending.replay(snapshot))
    }

    @Test
    fun overflowCannotEvictTheUnconfirmedHeadOrChangePredictions() {
        repeat(35) { pending.enqueue("id-$it", GameAction.UpdateLife("guest", 1)) }
        val retry = pending.snapshot()
        assertEquals(true, pending.full.value)
        assertEquals((0..31).map { "id-$it" }, retry.map { it.clientActionId })
        assertEquals(72, pending.replay(snapshot).players.single().life)
        repeat(32) { pending.acknowledge("id-$it") }
        assertEquals(false, pending.full.value)
        assertSame(snapshot, pending.replay(snapshot))
    }
}
