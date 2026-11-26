package com.phaseshift.app

import com.phaseshift.app.data.network.DataChannelChunkCodec
import com.phaseshift.app.data.network.NetworkEnvelope
import com.phaseshift.app.data.network.NetworkEnvelopeCodec
import com.phaseshift.app.game.model.BattlefieldRow
import com.phaseshift.app.game.model.CardInstance
import com.phaseshift.app.game.model.GameAction
import com.phaseshift.app.game.model.GameReducer
import com.phaseshift.app.game.model.GameZone
import com.phaseshift.app.game.model.MatchState
import com.phaseshift.app.game.model.PlayerState
import com.phaseshift.app.game.model.TurnPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiplayerScalingUnitTest {

    private fun buildFourPlayerMatch(
        cardsPerPlayer: Int = 12,
        startingPlayerId: String = "p1"
    ): MatchState {
        val players = listOf(
            PlayerState(playerId = "p1", name = "Alice", life = 40, friendCode = "PS-1111", seatColorIndex = 0),
            PlayerState(playerId = "p2", name = "Bob", life = 40, friendCode = "PS-2222", seatColorIndex = 1),
            PlayerState(playerId = "p3", name = "Cara", life = 40, friendCode = "PS-3333", seatColorIndex = 2),
            PlayerState(playerId = "p4", name = "Dan", life = 40, friendCode = "PS-4444", seatColorIndex = 3)
        )
        val initialCards = players.flatMap { player ->
            (1..cardsPerPlayer).map { i ->
                CardInstance(
                    instanceId = "${player.playerId}_card_$i",
                    oracleId = "oracle_${player.playerId}_$i",
                    name = "${player.name}'s Relic #$i",
                    manaCost = "{2}{U}",
                    typeLine = if (i % 3 == 0) "Basic Land — Island" else "Creature — Wizard",
                    oracleText = "Whenever this permanent enters the battlefield, scry 1 and draw a card if you control another Wizard.",
                    power = if (i % 3 == 0) null else "2",
                    toughness = if (i % 3 == 0) null else "2",
                    ownerId = player.playerId,
                    controllerId = player.playerId,
                    zone = GameZone.LIBRARY
                )
            }
        }
        return GameReducer.reduce(
            MatchState(
                matchId = "init",
                players = emptyList(),
                cards = emptyList(),
                activePlayerId = ""
            ),
            GameAction.StartMatch(
                matchId = "pod-match-1",
                players = players,
                initialCards = initialCards,
                startingHandSize = 7,
                randomSeed = 4242L,
                isMultiplayerMatch = true,
                startingPlayerId = startingPlayerId,
                timestamp = 1_000L
            )
        )
    }

    @Test
    fun dataChannelChunkCodec_roundTripsLarge4PlayerSnapshotAndPassesSmallGzipThrough() {
        // 400 cards (4-player Commander pod) with unique oracle text to force >14KB GZIP payload
        val players = listOf(
            PlayerState("p1", "Alice", 40, seatColorIndex = 0),
            PlayerState("p2", "Bob", 40, seatColorIndex = 1),
            PlayerState("p3", "Cara", 40, seatColorIndex = 2),
            PlayerState("p4", "Dan", 40, seatColorIndex = 3)
        )
        val cards = players.flatMap { p ->
            (1..100).map { idx ->
                CardInstance(
                    instanceId = "${p.playerId}-uuid-$idx-${idx * 7919}",
                    oracleId = "oracle-$idx-${p.playerId}-${idx * 104729}",
                    name = "Commander Card ${p.playerId.uppercase()} #$idx — ${(idx * 31).toString(16)}",
                    manaCost = "{${idx % 6}}{W}{U}{B}",
                    typeLine = "Legendary Creature — Elder Dragon #$idx",
                    oracleText = "Unique rules text #${idx * 997} for ${p.name}: Flying, ward {${idx % 4}}, whenever you cast spell #$idx reveal top ${idx % 5 + 1} cards and put one into your hand (${(idx * 1234567L).toString(36)}).",
                    power = "${idx % 9 + 1}",
                    toughness = "${idx % 7 + 1}",
                    imageUri = "https://cards.scryfall.io/normal/front/${idx % 9}/${idx % 7}/${p.playerId}_card_$idx.jpg",
                    ownerId = p.playerId,
                    controllerId = p.playerId,
                    zone = GameZone.LIBRARY
                )
            }
        }
        val state = GameReducer.reduce(
            MatchState(
                matchId = "init",
                players = emptyList(),
                cards = emptyList(),
                activePlayerId = ""
            ),
            GameAction.StartMatch(
                matchId = "commander-4p-large",
                players = players,
                initialCards = cards,
                startingHandSize = 7,
                randomSeed = 99L,
                isMultiplayerMatch = true,
                timestamp = 2_000L
            )
        )

        val snapshot = NetworkEnvelope.StateSnapshot(
            matchState = state,
            seq = 12L,
            lastAckedClientActionIds = mapOf("p2" to "act-22", "p3" to "act-33")
        )
        val (gzipBytes, base64) = NetworkEnvelopeCodec.encodeToGzipAndBase64(snapshot)
        assertTrue("Expected large 4P snapshot > 14KB, got ${gzipBytes.size}", gzipBytes.size > 14_000)

        val frames = DataChannelChunkCodec.encodeFrames(gzipBytes, maxChunkBytes = 14_000)
        assertTrue("Large snapshot must split into multiple frames", frames.size >= 2)
        assertTrue(frames.all { DataChannelChunkCodec.isChunkedFrame(it) })

        // Reassemble out-of-order to verify robustness
        val reassembler = DataChannelChunkCodec.Reassembler()
        var completed: ByteArray? = null
        for (frame in frames.reversed()) {
            val result = reassembler.accept(frame)
            if (result != null) completed = result
        }
        assertNotNull(completed)
        val decoded = NetworkEnvelopeCodec.decodeFromBytes(completed!!, isGzipped = true) as NetworkEnvelope.StateSnapshot
        assertEquals(snapshot.seq, decoded.seq)
        assertEquals(snapshot.lastAckedClientActionIds, decoded.lastAckedClientActionIds)
        assertEquals(400, decoded.matchState.cards.size)
        assertEquals(4, decoded.matchState.players.size)

        // Base64 single-pass output must decode identically
        val decodedB64 = NetworkEnvelopeCodec.decodeFromBase64Gzip(base64) as NetworkEnvelope.StateSnapshot
        assertEquals(decoded.matchState.matchId, decodedB64.matchState.matchId)

        // Small compact AppliedAction must NOT be chunked
        val smallAction = NetworkEnvelope.AppliedAction(
            matchId = state.matchId,
            seq = 13L,
            actorPlayerId = "p1",
            action = GameAction.TapCard(instanceId = cards.first().instanceId, timestamp = 2_500L),
            clientActionId = "client-1"
        )
        val smallBytes = NetworkEnvelopeCodec.encodeToGzipBytes(smallAction)
        val smallFrames = DataChannelChunkCodec.encodeFrames(smallBytes)
        assertEquals(1, smallFrames.size)
        assertFalse(DataChannelChunkCodec.isChunkedFrame(smallFrames.first()))
        assertEquals(smallBytes.toList(), reassembler.accept(smallFrames.first())?.toList())
    }

    @Test
    fun networkEnvelopeCodec_roundTripsAppliedActionAndActionRequestWithClientActionId() {
        val action = GameAction.UpdateLife(playerId = "p2", delta = -3, poisonDelta = 1, timestamp = 5_000L)
        val req = NetworkEnvelope.ActionRequest(
            senderPlayerId = "p2",
            action = action,
            clientActionId = "guest-req-77"
        )
        val decodedReq = NetworkEnvelopeCodec.decodeFromBase64Gzip(
            NetworkEnvelopeCodec.encodeToBase64Gzip(req)
        ) as NetworkEnvelope.ActionRequest
        assertEquals("guest-req-77", decodedReq.clientActionId)
        assertEquals("p2", decodedReq.senderPlayerId)
        assertEquals(action, decodedReq.action)

        val applied = NetworkEnvelope.AppliedAction(
            matchId = "m-1",
            seq = 42L,
            actorPlayerId = "p2",
            action = action,
            clientActionId = "guest-req-77",
            elapsedMatchSeconds = 185L
        )
        val decodedApplied = NetworkEnvelopeCodec.decodeFromBase64Gzip(
            NetworkEnvelopeCodec.encodeToBase64Gzip(applied)
        ) as NetworkEnvelope.AppliedAction
        assertEquals(42L, decodedApplied.seq)
        assertEquals("guest-req-77", decodedApplied.clientActionId)
        assertEquals(185L, decodedApplied.elapsedMatchSeconds)
        assertEquals(action, decodedApplied.action)
    }

    @Test
    fun fourPlayerReducer_neverAutoConcedesAtZeroLifePoisonOrCommanderDamage() {
        var state = buildFourPlayerMatch()
        // Drop Bob to -15 life and 12 poison counters (e.g., Platinum Angel / Phyrexian Unlife in play)
        state = GameReducer.reduce(
            state,
            GameAction.UpdateLife(playerId = "p2", delta = -55, poisonDelta = 12, timestamp = 2_000L)
        )
        // Deal 25 commander damage from Alice to Bob
        state = GameReducer.reduce(
            state,
            GameAction.UpdateCommanderDamage(
                playerId = "p2",
                commanderName = "p1",
                delta = 25,
                alsoAdjustLife = true,
                timestamp = 2_100L
            )
        )
        val bob = state.playerById("p2")!!
        assertEquals(-40, bob.life)
        assertEquals(12, bob.poisonCounters)
        assertEquals(25, bob.commanderDamageReceived["p1"])
        // CRITICAL: Must NEVER auto-concede! Manual concession only!
        assertTrue("Must not auto-concede at <=0 life, >=10 poison, or >=21 commander dmg", state.concededPlayerIds.isEmpty())
        assertTrue(state.eliminationOrder.isEmpty())
        assertEquals(4, state.activeNonConcededPlayers().size)
    }

    @Test
    fun fourPlayerReducer_manualConcedeCleansUpRule800_4aAndAdvancesClockwiseTurn() {
        var state = buildFourPlayerMatch(startingPlayerId = "p2")

        // Put one of p2's own cards on battlefield, one on stack, spawn a p2 token, and have p2 steal a p1 card
        val p2OwnBoardCard = state.cardsInZone("p2", GameZone.HAND)[0]
        val p2StackSpell = state.cardsInZone("p2", GameZone.HAND)[1]
        val p1StolenCard = state.cardsInZone("p1", GameZone.HAND)[0]

        state = GameReducer.reduce(state, GameAction.MoveCard(p2OwnBoardCard.instanceId, GameZone.BATTLEFIELD, timestamp = 2_000L))
        state = GameReducer.reduce(state, GameAction.MoveCard(p2StackSpell.instanceId, GameZone.STACK, timestamp = 2_100L))
        state = GameReducer.reduce(
            state,
            GameAction.SpawnToken(
                instanceId = "p2_token_1",
                controllerId = "p2",
                name = "Treasure",
                typeLine = "Token Artifact — Treasure",
                timestamp = 2_200L
            )
        )
        state = GameReducer.reduce(
            state,
            GameAction.MoveCard(
                instanceId = p1StolenCard.instanceId,
                targetZone = GameZone.BATTLEFIELD,
                newControllerId = "p2",
                targetRow = BattlefieldRow.FRONTLINE,
                timestamp = 2_300L
            )
        )
        state = GameReducer.reduce(
            state,
            GameAction.AddArrow(
                arrowId = "arrow-1",
                sourceCardId = p2OwnBoardCard.instanceId,
                targetId = "PLAYER_p3",
                timestamp = 2_400L
            )
        )
        state = GameReducer.reduce(
            state,
            GameAction.SendPriorityAlert(playerId = "p2", message = "In response!", timestamp = 2_500L)
        )

        // Verify setup before concession
        assertEquals("p2", state.activePlayerId)
        assertEquals("p2", state.cards.first { it.instanceId == p1StolenCard.instanceId }.controllerId)

        // Manual concede by p2
        state = GameReducer.reduce(state, GameAction.ConcedePlayer(playerId = "p2", timestamp = 3_000L))

        assertTrue("p2" in state.concededPlayerIds)
        assertEquals(listOf("p2"), state.eliminationOrder)
        // Rule 800.4a cleanup: p2's token is gone, p2's owned cards left battlefield/stack
        assertNull(state.cards.firstOrNull { it.instanceId == "p2_token_1" })
        assertTrue(state.cards.none { it.ownerId == "p2" && (it.zone == GameZone.BATTLEFIELD || it.zone == GameZone.STACK) })
        // Stolen permanent returns to owner p1
        val returnedCard = state.cards.first { it.instanceId == p1StolenCard.instanceId }
        assertEquals("p1", returnedCard.controllerId)
        assertEquals(GameZone.BATTLEFIELD, returnedCard.zone)
        // Stale arrows and priority alerts cleared
        assertTrue(state.arrows.isEmpty())
        assertTrue(state.effectivePriorityAlerts().isEmpty())
        // Turn hands off clockwise to p3
        assertEquals("p3", state.activePlayerId)
        assertEquals(TurnPhase.UNTAP, state.currentPhase)

        // Subsequent turn passes skip conceded p2: p3 -> p4 -> p1 -> p3
        state = GameReducer.reduce(state, GameAction.AdvancePhase(passTurn = true, timestamp = 3_100L))
        assertEquals("p4", state.activePlayerId)
        state = GameReducer.reduce(state, GameAction.AdvancePhase(passTurn = true, timestamp = 3_200L))
        assertEquals("p1", state.activePlayerId)
        state = GameReducer.reduce(state, GameAction.AdvancePhase(passTurn = true, timestamp = 3_300L))
        assertEquals("p3", state.activePlayerId)
    }

    @Test
    fun fourPlayerReducer_concurrentPriorityAlertsAndControlRequests() {
        var state = buildFourPlayerMatch()
        val p1Card = state.cardsInZone("p1", GameZone.HAND).first()
        val p3Card = state.cardsInZone("p3", GameZone.HAND).first()
        state = GameReducer.reduce(state, GameAction.MoveCard(p1Card.instanceId, GameZone.BATTLEFIELD, timestamp = 2_000L))
        state = GameReducer.reduce(state, GameAction.MoveCard(p3Card.instanceId, GameZone.BATTLEFIELD, timestamp = 2_050L))

        // Two opponents ping priority simultaneously
        state = GameReducer.reduce(state, GameAction.SendPriorityAlert("p2", "Counterspell?", timestamp = 2_100L))
        state = GameReducer.reduce(state, GameAction.SendPriorityAlert("p3", "Trigger on stack!", timestamp = 2_200L))
        val alerts = state.effectivePriorityAlerts()
        assertEquals(2, alerts.size)
        val p2Alert = alerts.first { it.senderPlayerId == "p2" }

        // Dismiss only p2's alert by alertId -> p3's alert stays visible
        state = GameReducer.reduce(
            state,
            GameAction.DismissPriorityAlert(alertId = p2Alert.alertId, senderPlayerId = "p2", timestamp = 2_300L)
        )
        assertEquals(1, state.effectivePriorityAlerts().size)
        assertEquals("p3", state.effectivePriorityAlerts().first().senderPlayerId)

        // Two concurrent control requests to different controllers
        state = GameReducer.reduce(state, GameAction.RequestCardControl(requesterId = "p2", cardId = p1Card.instanceId, timestamp = 2_400L))
        state = GameReducer.reduce(state, GameAction.RequestCardControl(requesterId = "p4", cardId = p3Card.instanceId, timestamp = 2_500L))
        val requests = state.effectiveControlRequests()
        assertEquals(2, requests.size)
        val reqForP1 = requests.first { it.currentControllerId == "p1" }

        // p1 approves p2's request by requestId -> p1's card moves to p2, p4's request remains pending
        state = GameReducer.reduce(
            state,
            GameAction.RespondControlRequest(responderId = "p1", accept = true, requestId = reqForP1.requestId, timestamp = 2_600L)
        )
        assertEquals("p2", state.cards.first { it.instanceId == p1Card.instanceId }.controllerId)
        assertEquals(1, state.effectiveControlRequests().size)
        assertEquals("p4", state.effectiveControlRequests().first().requesterPlayerId)
    }

    @Test
    fun fourPlayerReducer_absentPlayerExemptionIsHostOnlyAndPersistsInState() {
        var state = buildFourPlayerMatch()
        val exemptAction = GameAction.SetPlayerAbsentExempt(playerId = "p3", exempt = true, timestamp = 2_000L)

        assertFalse(
            "Guest must not authorize absent exemption",
            GameReducer.isActionAuthorized(state, "p2", exemptAction, isMultiplayer = true)
        )
        assertTrue(
            "Host must authorize absent exemption",
            GameReducer.isActionAuthorized(state, "p1", exemptAction, isMultiplayer = true)
        )

        state = GameReducer.reduce(state, exemptAction)
        assertTrue("p3" in state.absentExemptPlayerIds)

        state = GameReducer.reduce(state, GameAction.SetPlayerAbsentExempt(playerId = "p3", exempt = false, timestamp = 2_100L))
        assertFalse("p3" in state.absentExemptPlayerIds)
    }

    @Test
    fun deterministicAppliedActionReplay_matchesHostStateExactlyAcrossFourPlayers() {
        var hostState = buildFourPlayerMatch(startingPlayerId = "p1")
        var guestState = hostState // Initial StateSnapshot sync

        val p1Card = hostState.cardsInZone("p1", GameZone.HAND).first()
        val p2Card = hostState.cardsInZone("p2", GameZone.HAND).first()

        val actionSequence = listOf(
            "p1" to GameAction.DrawCard("p1", count = 1, timestamp = 2_000L),
            "p1" to GameAction.MoveCard(p1Card.instanceId, GameZone.BATTLEFIELD, timestamp = 2_100L),
            "p1" to GameAction.TapCard(p1Card.instanceId, timestamp = 2_200L),
            "p1" to GameAction.ShuffleLibrary("p1", randomSeed = 7777L, timestamp = 2_300L),
            "p2" to GameAction.MoveCard(p2Card.instanceId, GameZone.BATTLEFIELD, timestamp = 2_400L),
            "p2" to GameAction.DiscardRandom("p2", count = 1, randomSeed = 8888L, timestamp = 2_500L),
            "p3" to GameAction.UpdateCommanderDamage("p3", commanderName = "p1", delta = 4, alsoAdjustLife = true, timestamp = 2_600L),
            "p1" to GameAction.AddArrow("arr-4p", p1Card.instanceId, p2Card.instanceId, 0xFFEF4444L, timestamp = 2_700L),
            "p1" to GameAction.AdvancePhase(passTurn = true, timestamp = 2_800L)
        )

        var seq = 1L
        for ((actor, action) in actionSequence) {
            hostState = GameReducer.reduce(hostState, action)

            // Simulate sending compact AppliedAction over wire and replaying on Guest
            val wireEnvelope = NetworkEnvelope.AppliedAction(
                matchId = hostState.matchId,
                seq = seq++,
                actorPlayerId = actor,
                action = action,
                clientActionId = "cid-$seq"
            )
            val decoded = NetworkEnvelopeCodec.decodeFromBytes(
                NetworkEnvelopeCodec.encodeToGzipBytes(wireEnvelope),
                isGzipped = true
            ) as NetworkEnvelope.AppliedAction
            guestState = GameReducer.reduce(guestState, decoded.action)
        }

        assertEquals(hostState, guestState)
        assertEquals("p2", guestState.activePlayerId)
        assertEquals(36, guestState.playerById("p3")!!.life)
    }

    @Test
    fun stackedLands_untappedStackStaysFirstWhileTappedLandSlidesRight() {
        val forests = (1..4).map { i ->
            CardInstance(
                instanceId = "forest_$i",
                oracleId = "oracle_forest",
                name = "Forest",
                typeLine = "Basic Land — Forest",
                ownerId = "p1",
                controllerId = "p1",
                zone = GameZone.BATTLEFIELD,
                row = BattlefieldRow.BACKLINE,
                isTapped = i == 1 // First Forest tapped (just like tapping primaryCard on the stack!)
            )
        }
        val islands = (1..2).map { i ->
            CardInstance(
                instanceId = "island_$i",
                oracleId = "oracle_island",
                name = "Island",
                typeLine = "Basic Land — Island",
                ownerId = "p1",
                controllerId = "p1",
                zone = GameZone.BATTLEFIELD,
                row = BattlefieldRow.BACKLINE,
                isTapped = false
            )
        }
        val allBoard = forests + islands
        val (sortedLands, _) = com.phaseshift.app.ui.partitionBacklineCards(allBoard)
        val groups = com.phaseshift.app.ui.groupBattlefieldCards(
            laneCards = sortedLands,
            allControllerBattlefield = allBoard,
            arrowCardIds = emptySet()
        )
        assertEquals(3, groups.size)
        // Slot 0: remaining 3 untapped Forests stay pinned in the tap spot!
        assertEquals("Forest", groups[0].primaryCard.name)
        assertFalse(groups[0].primaryCard.isTapped)
        assertEquals(3, groups[0].stackCount)
        // Slot 1: tapped Forest slides over to the right!
        assertEquals("Forest", groups[1].primaryCard.name)
        assertTrue(groups[1].primaryCard.isTapped)
        assertEquals(1, groups[1].stackCount)
        // Slot 2: untapped Islands stay intact
        assertEquals("Island", groups[2].primaryCard.name)
        assertFalse(groups[2].primaryCard.isTapped)
        assertEquals(2, groups[2].stackCount)
    }
}
