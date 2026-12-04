package com.omnislate.app

import com.omnislate.app.data.network.DataChannelChunkCodec
import com.omnislate.app.data.network.IncomingGuestSeatResolution
import com.omnislate.app.data.network.LobbyRoomState
import com.omnislate.app.data.network.LocalSeatResolution
import com.omnislate.app.data.network.MatchResumeCoordinator
import com.omnislate.app.data.network.MultiplayerRole
import com.omnislate.app.data.network.NetworkEnvelope
import com.omnislate.app.data.network.NetworkEnvelopeCodec
import com.omnislate.app.data.network.PeerSeatStatus
import com.omnislate.app.data.network.ResumeSeatVerification
import com.omnislate.app.data.network.RoomPhase
import com.omnislate.app.data.network.RoomSeatInfo
import com.omnislate.app.data.network.SmartResumeLocalAction
import com.omnislate.app.data.persistence.MatchPersistenceRepository
import com.omnislate.app.data.persistence.SavedMatchSeatSummary
import com.omnislate.app.data.remote.ScryfallBulkDataDto
import com.omnislate.app.data.remote.ScryfallOracleSyncer
import com.omnislate.app.game.model.BattlefieldRow
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameAction
import com.omnislate.app.game.model.GameReducer
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.MatchState
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.game.model.TurnPhase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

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
        val (sortedLands, _) = com.omnislate.app.ui.partitionBacklineCards(allBoard)
        val groups = com.omnislate.app.ui.groupBattlefieldCards(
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

    @Test
    fun resumeCoordinator_2pAnd4pHostSwapPreservesIdentityClockwiseOrderAndPrivateZones() {
        // Build a 4P match using production seat IDs (player_1, opponent_1, player_3, player_4)
        val players = listOf(
            PlayerState(playerId = "player_1", name = "Alice", life = 37, friendCode = "PS-AAAA", seatColorIndex = 0),
            PlayerState(playerId = "opponent_1", name = "Bob", life = 34, friendCode = "PS-BBBB", seatColorIndex = 1),
            PlayerState(playerId = "player_3", name = "Cara", life = 40, friendCode = "PS-CCCC", seatColorIndex = 2),
            PlayerState(playerId = "player_4", name = "Dan", life = 29, friendCode = "PS-DDDD", seatColorIndex = 3)
        )
        val initialCards = players.flatMap { p ->
            (1..10).map { i ->
                CardInstance(
                    instanceId = "${p.playerId}_c$i",
                    oracleId = "oracle_${p.playerId}_$i",
                    name = "${p.name} Card #$i",
                    typeLine = "Creature — Wizard",
                    ownerId = p.playerId,
                    controllerId = p.playerId,
                    zone = GameZone.LIBRARY
                )
            }
        }
        var state = GameReducer.reduce(
            MatchState(matchId = "init", players = emptyList(), cards = emptyList(), activePlayerId = ""),
            GameAction.StartMatch(
                matchId = "pod-resume-4p",
                players = players,
                initialCards = initialCards,
                startingHandSize = 7,
                randomSeed = 12345L,
                isMultiplayerMatch = true,
                startingPlayerId = "player_1",
                timestamp = 1_000L
            )
        )
        // Advance two turns so it's Cara's (player_3's) turn and stateVersion has progressed
        state = GameReducer.reduce(state, GameAction.AdvancePhase(passTurn = true, timestamp = 2_000L))
        state = GameReducer.reduce(state, GameAction.AdvancePhase(passTurn = true, timestamp = 3_000L))
        assertEquals("player_3", state.activePlayerId)
        assertEquals(3L, state.stateVersion)

        // Scenario: Original Guest Bob (opponent_1) OR Cara (player_3) hosts the resumed match!
        val caraResolution = MatchResumeCoordinator.resolveLocalSeatForSavedMatch(
            matchState = state,
            localFriendCode = "ps-cccc",
            localDisplayName = "Cara Renamed"
        )
        assertTrue(caraResolution is LocalSeatResolution.Resolved)
        val caraSeat = (caraResolution as LocalSeatResolution.Resolved).seat
        assertEquals("player_3", caraSeat.playerId)
        assertTrue(caraResolution.matchedByFriendCode)

        val caraHostPlan = MatchResumeCoordinator.buildResumedHostSeatPlan(
            matchState = state,
            hostSeatPlayerId = caraSeat.playerId,
            localFriendCode = "PS-CCCC",
            localDisplayName = "Cara"
        )
        assertNotNull(caraHostPlan)
        val resumedState = caraHostPlan!!.updatedMatchState
        // Clockwise order and active turn MUST remain untouched!
        assertEquals(listOf("player_1", "opponent_1", "player_3", "player_4"), resumedState.players.map { it.playerId })
        assertEquals("player_3", resumedState.activePlayerId)
        assertEquals("player_3", resumedState.hostPlayerId)
        assertEquals("player_3", resumedState.effectiveHostPlayerId())
        assertEquals(listOf("player_1", "opponent_1", "player_4"), caraHostPlan.guestSeats.map { it.playerId })

        // Host-only reducer actions now authorize Cara (new Host) and reject Alice (former Host)
        val exemptAction = GameAction.SetPlayerAbsentExempt(playerId = "player_4", exempt = true, timestamp = 4_000L)
        assertTrue(GameReducer.isActionAuthorized(resumedState, "player_3", exemptAction, isMultiplayer = true))
        assertFalse(GameReducer.isActionAuthorized(resumedState, "player_1", exemptAction, isMultiplayer = true))

        // Original Host Alice (player_1) now joins as Guest -> MUST map back to player_1 (NOT opponent_1!)
        val aliceIncoming = MatchResumeCoordinator.resolveIncomingGuestSeat(
            matchState = resumedState,
            hostSeatPlayerId = "player_3",
            hostFriendCode = "PS-CCCC",
            guestFriendCode = "PS-AAAA",
            guestDisplayName = "Alice",
            claimedSeatId = null,
            assignedFriendCodesBySeat = emptyMap()
        )
        assertTrue(aliceIncoming is IncomingGuestSeatResolution.Assigned)
        assertEquals("player_1", (aliceIncoming as IncomingGuestSeatResolution.Assigned).seat.playerId)

        val aliceResolvedFromMatch = MatchResumeCoordinator.resolveGuestSeatFromMatchSnapshot(
            matchState = resumedState,
            localFriendCode = "PS-AAAA",
            currentSeatId = "opponent_1",
            localDisplayName = "Alice"
        )
        assertEquals("player_1", aliceResolvedFromMatch)

        val roomSnapshot = LobbyRoomState(
            roomId = "room_pod-resume-4p",
            hostSeatPlayerId = "player_3",
            resumedMatchId = "pod-resume-4p",
            seats = listOf(
                RoomSeatInfo("player_1", "Alice", friendCode = "PS-AAAA", isHost = false, isConnected = true),
                RoomSeatInfo("opponent_1", "Bob", friendCode = "PS-BBBB", isHost = false, isConnected = true),
                RoomSeatInfo("player_3", "Cara", friendCode = "PS-CCCC", isHost = true, isConnected = true),
                RoomSeatInfo("player_4", "Dan", friendCode = "PS-DDDD", isHost = false, isConnected = false)
            )
        )
        assertEquals(
            "player_1",
            MatchResumeCoordinator.resolveGuestSeatFromRoomSnapshot(roomSnapshot, "PS-AAAA", null, "Alice")
        )
        assertEquals(
            "opponent_1",
            MatchResumeCoordinator.resolveGuestSeatFromRoomSnapshot(roomSnapshot, "PS-BBBB", null, "Bob")
        )

        // Private zone visibility: Alice sees Alice's hand, NOT Cara's hand; Cara sees Cara's hand, NOT Alice's!
        val aliceHandCard = resumedState.cardsInZone("player_1", GameZone.HAND).first()
        val caraHandCard = resumedState.cardsInZone("player_3", GameZone.HAND).first()
        assertTrue(aliceHandCard.canViewerSeeIdentity("player_1", isMultiplayer = true))
        assertFalse(aliceHandCard.canViewerSeeIdentity("player_3", isMultiplayer = true))
        assertTrue(caraHandCard.canViewerSeeIdentity("player_3", isMultiplayer = true))
        assertFalse(caraHandCard.canViewerSeeIdentity("player_1", isMultiplayer = true))
    }

    @Test
    fun resumeCoordinator_rejectsDuplicateIdentityAndUnknownPeerConflicts() {
        val state = buildFourPlayerMatch()

        // 1. Peer presenting Host's own friendCode is rejected as duplicate identity
        val dupHost = MatchResumeCoordinator.resolveIncomingGuestSeat(
            matchState = state,
            hostSeatPlayerId = "p1",
            hostFriendCode = "PS-1111",
            guestFriendCode = "PS-1111",
            guestDisplayName = "Alice Clone",
            claimedSeatId = "p2",
            assignedFriendCodesBySeat = emptyMap()
        )
        assertTrue(dupHost is IncomingGuestSeatResolution.Rejected)

        // 2. Peer with an unknown friendCode cannot hijack a coded pod seat
        val unknownPeer = MatchResumeCoordinator.resolveIncomingGuestSeat(
            matchState = state,
            hostSeatPlayerId = "p1",
            hostFriendCode = "PS-1111",
            guestFriendCode = "PS-9999",
            guestDisplayName = "Stranger",
            claimedSeatId = "p2",
            assignedFriendCodesBySeat = emptyMap()
        )
        assertTrue(unknownPeer is IncomingGuestSeatResolution.Rejected)

        // 3. Seat already occupied by a different friendCode is rejected
        val occupied = MatchResumeCoordinator.resolveIncomingGuestSeat(
            matchState = state,
            hostSeatPlayerId = "p1",
            hostFriendCode = "PS-1111",
            guestFriendCode = "PS-2222",
            guestDisplayName = "Bob",
            claimedSeatId = "p2",
            assignedFriendCodesBySeat = mapOf("p2" to "PS-OTHER")
        )
        assertTrue(occupied is IncomingGuestSeatResolution.Rejected)

        // 4. Legitimate coded peer reconnecting into their own seat succeeds
        val reconnectOk = MatchResumeCoordinator.resolveIncomingGuestSeat(
            matchState = state,
            hostSeatPlayerId = "p1",
            hostFriendCode = "PS-1111",
            guestFriendCode = "PS-2222",
            guestDisplayName = "Bob",
            claimedSeatId = "p2",
            assignedFriendCodesBySeat = mapOf("p2" to "PS-2222")
        )
        assertTrue(reconnectOk is IncomingGuestSeatResolution.Assigned)
        assertEquals("p2", (reconnectOk as IncomingGuestSeatResolution.Assigned).seat.playerId)
    }

    @Test
    fun resumeCoordinator_detectsStaleSaveMismatchAndBreaksSimultaneousHostDeadlock() {
        // Exact match -> VERIFIED
        assertEquals(
            ResumeSeatVerification.VERIFIED,
            MatchResumeCoordinator.evaluateResumeHandshake(
                hostMatchId = "m-1", hostVersion = 18L, hostTurn = 5, hostTimestamp = 10_000L,
                guestMatchId = "m-1", guestVersion = 18L, guestTurn = 5, guestTimestamp = 10_500L
            )
        )
        // Host ahead -> HOST_NEWER (safe sync)
        assertEquals(
            ResumeSeatVerification.HOST_NEWER,
            MatchResumeCoordinator.evaluateResumeHandshake(
                hostMatchId = "m-1", hostVersion = 20L, hostTurn = 5, hostTimestamp = 10_000L,
                guestMatchId = "m-1", guestVersion = 18L, guestTurn = 5, guestTimestamp = 10_000L
            )
        )
        // Guest ahead -> GUEST_NEWER (warns Host that Guest has newer save)
        assertEquals(
            ResumeSeatVerification.GUEST_NEWER,
            MatchResumeCoordinator.evaluateResumeHandshake(
                hostMatchId = "m-1", hostVersion = 18L, hostTurn = 5, hostTimestamp = 10_000L,
                guestMatchId = "m-1", guestVersion = 22L, guestTurn = 6, guestTimestamp = 15_000L
            )
        )
        // Different saved matchId -> MATCH_MISMATCH
        assertEquals(
            ResumeSeatVerification.MATCH_MISMATCH,
            MatchResumeCoordinator.evaluateResumeHandshake(
                hostMatchId = "m-1", hostVersion = 18L, hostTurn = 5, hostTimestamp = 10_000L,
                guestMatchId = "m-other", guestVersion = 18L, guestTurn = 5, guestTimestamp = 10_000L
            )
        )

        // Simultaneous Host deadlock breaker: fresher save always wins Host
        assertTrue(
            MatchResumeCoordinator.shouldYieldSimultaneousResumeHost(
                localFriendCode = "PS-AAAA", localVersion = 10L, localTurn = 3, localTimestamp = 5_000L,
                peerFriendCode = "PS-ZZZZ", peerVersion = 12L, peerTurn = 4, peerTimestamp = 8_000L
            )
        )
        assertFalse(
            MatchResumeCoordinator.shouldYieldSimultaneousResumeHost(
                localFriendCode = "PS-ZZZZ", localVersion = 12L, localTurn = 4, localTimestamp = 8_000L,
                peerFriendCode = "PS-AAAA", peerVersion = 10L, peerTurn = 3, peerTimestamp = 5_000L
            )
        )

        // Simultaneous Host deadlock breaker on equal freshness across 4 players ->
        // strictly transitive: exactly ONE player never yields!
        val podCodes = listOf("PS-4444", "PS-1111", "PS-3333", "PS-2222")
        val winners = podCodes.filter { local ->
            podCodes.filter { it != local }.none { peer ->
                MatchResumeCoordinator.shouldYieldSimultaneousResumeHost(
                    localFriendCode = local, localVersion = 15L, localTurn = 4, localTimestamp = 10_000L,
                    peerFriendCode = peer, peerVersion = 15L, peerTurn = 4, peerTimestamp = 10_500L
                )
            }
        }
        assertEquals(listOf("PS-1111"), winners)

        // Live IN_MATCH host ALWAYS keeps Host over a cold PRE_MATCH Resume Room,
        // even if the cold peer has a lexicographically smaller friendCode!
        assertTrue(
            MatchResumeCoordinator.shouldYieldSimultaneousResumeHost(
                localFriendCode = "PS-AAAA", localVersion = 15L, localTurn = 4, localTimestamp = 10_000L,
                peerFriendCode = "PS-ZZZZ", peerVersion = 15L, peerTurn = 4, peerTimestamp = 10_000L,
                localIsLiveInMatch = false, peerIsLiveInMatch = true
            )
        )
        assertFalse(
            MatchResumeCoordinator.shouldYieldSimultaneousResumeHost(
                localFriendCode = "PS-ZZZZ", localVersion = 15L, localTurn = 4, localTimestamp = 10_000L,
                peerFriendCode = "PS-AAAA", peerVersion = 15L, peerTurn = 4, peerTimestamp = 10_000L,
                localIsLiveInMatch = true, peerIsLiveInMatch = false
            )
        )

        // Smart 1-tap Resume decision:
        // 1. Always join a live IN_MATCH host
        assertTrue(
            MatchResumeCoordinator.shouldJoinPeerOnSmartResume(
                localVersion = 20L, localTurn = 5, localTimestamp = 12_000L,
                peerVersion = 18L, peerTurn = 5, peerTimestamp = 10_000L,
                peerIsLiveInMatch = true
            )
        )
        // 2. Join a PRE_MATCH Resume Room host with equal or newer save
        assertTrue(
            MatchResumeCoordinator.shouldJoinPeerOnSmartResume(
                localVersion = 18L, localTurn = 5, localTimestamp = 10_000L,
                peerVersion = 18L, peerTurn = 5, peerTimestamp = 10_000L,
                peerIsLiveInMatch = false
            )
        )
        // 3. Only open as Host if peer is PRE_MATCH and our local save is strictly newer
        assertFalse(
            MatchResumeCoordinator.shouldJoinPeerOnSmartResume(
                localVersion = 22L, localTurn = 6, localTimestamp = 15_000L,
                peerVersion = 18L, peerTurn = 5, peerTimestamp = 10_000L,
                peerIsLiveInMatch = false
            )
        )
    }

    @Test
    fun resumeCoordinator_legacySaveWithoutFriendCodesResolvesByUniqueNameOrPromptsAmbiguous() {
        val legacyState = MatchState(
            matchId = "legacy-2p",
            players = listOf(
                PlayerState(playerId = "player_1", name = "Alex", life = 20, friendCode = null),
                PlayerState(playerId = "opponent_1", name = "Sam", life = 17, friendCode = null)
            ),
            cards = emptyList(),
            activePlayerId = "opponent_1",
            isMultiplayerMatch = true
        )

        // Unique display name matches Sam -> opponent_1 without overwriting with Alex
        val byName = MatchResumeCoordinator.resolveLocalSeatForSavedMatch(
            matchState = legacyState,
            localFriendCode = "PS-SAM1",
            localDisplayName = "sam"
        )
        assertTrue(byName is LocalSeatResolution.Resolved)
        assertEquals("opponent_1", (byName as LocalSeatResolution.Resolved).seat.playerId)
        assertFalse(byName.matchedByFriendCode)

        // Unrecognized name returns Ambiguous so UI prompts the user rather than forcing player_1
        val ambiguous = MatchResumeCoordinator.resolveLocalSeatForSavedMatch(
            matchState = legacyState,
            localFriendCode = "PS-NEW9",
            localDisplayName = "RenamedPlayer"
        )
        assertTrue(ambiguous is LocalSeatResolution.Ambiguous)
        assertEquals(2, (ambiguous as LocalSeatResolution.Ambiguous).candidateSeats.size)

        // Summary lookup matches single uncoded seat when other seats already have friendCodes
        val summarySeats = listOf(
            SavedMatchSeatSummary("player_1", "Alex", "PS-ALEX"),
            SavedMatchSeatSummary("opponent_1", "Sam", null)
        )
        assertEquals(
            "opponent_1",
            MatchResumeCoordinator.resolveLocalSeatIdForSummary(summarySeats, "PS-SAM1", "DifferentName")
        )
    }

    @Test
    fun matchPersistenceRepository_roundTripsHostPlayerIdStateVersionAndSeatFriendCodes() = runBlocking {
        val tempRoot = Files.createTempDirectory("omnislate_resume_test").toFile()
        try {
            val repo = MatchPersistenceRepository(tempRoot)
            val base = buildFourPlayerMatch(cardsPerPlayer = 4)
            val swapped = MatchResumeCoordinator.buildResumedHostSeatPlan(
                matchState = base,
                hostSeatPlayerId = "p3",
                localFriendCode = "PS-3333"
            )!!.updatedMatchState
            val advanced = GameReducer.reduce(
                swapped,
                GameAction.UpdateLife(playerId = "p1", delta = -4, timestamp = 9_999L)
            )

            repo.saveMatch(advanced)
            val loaded = repo.loadMatch(advanced.matchId)
            assertNotNull(loaded)
            assertEquals("p3", loaded!!.hostPlayerId)
            assertEquals(advanced.stateVersion, loaded.stateVersion)
            assertEquals(listOf("PS-1111", "PS-2222", "PS-3333", "PS-4444"), loaded.players.map { it.friendCode })

            val summaries = repo.listSavedMatches()
            assertEquals(1, summaries.size)
            val summary = summaries.first()
            assertEquals("p3", summary.hostPlayerId)
            assertEquals(advanced.stateVersion, summary.stateVersion)
            assertEquals(4, summary.playerSeats.size)
            assertEquals("PS-3333", summary.playerSeats[2].friendCode)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun networkEnvelopeCodec_roundTripsMultiplayerUndoRequestAndUndoMetadata() {
        val undoReq = NetworkEnvelope.UndoRequest(senderPlayerId = "opponent_1")
        val decodedReq = NetworkEnvelopeCodec.decodeFromBase64Gzip(
            NetworkEnvelopeCodec.encodeToBase64Gzip(undoReq)
        ) as NetworkEnvelope.UndoRequest
        assertEquals("opponent_1", decodedReq.senderPlayerId)

        val state = buildFourPlayerMatch(cardsPerPlayer = 4)
        val applied = NetworkEnvelope.AppliedAction(
            matchId = state.matchId,
            seq = 50L,
            actorPlayerId = "p2",
            action = GameAction.UpdateLife("p2", delta = -2, timestamp = 6_000L),
            undoDepth = 48
        )
        val decodedApplied = NetworkEnvelopeCodec.decodeFromBase64Gzip(
            NetworkEnvelopeCodec.encodeToBase64Gzip(applied)
        ) as NetworkEnvelope.AppliedAction
        assertEquals(48, decodedApplied.undoDepth)

        val undoSnapshot = NetworkEnvelope.StateSnapshot(
            matchState = state,
            seq = 51L,
            undoDepth = 47,
            clearPendingActions = true
        )
        val decodedSnap = NetworkEnvelopeCodec.decodeFromBase64Gzip(
            NetworkEnvelopeCodec.encodeToBase64Gzip(undoSnapshot)
        ) as NetworkEnvelope.StateSnapshot
        assertEquals(47, decodedSnap.undoDepth)
        assertTrue(decodedSnap.clearPendingActions)
    }

    @Test
    fun matchStateUndoRules_respectAllowUndoAndOtherPlayersTurnSetting() {
        val base = buildFourPlayerMatch(cardsPerPlayer = 4, startingPlayerId = "p1")

        // Default: undo enabled on any turn
        val anyTurn = GameReducer.reduce(
            MatchState("init", emptyList(), "", cards = emptyList()),
            GameAction.StartMatch(
                matchId = "undo-rules-1",
                players = base.players,
                initialCards = base.cards,
                isMultiplayerMatch = true,
                startingPlayerId = "p1",
                allowUndo = true,
                allowUndoDuringOtherTurns = true
            )
        )
        assertTrue(anyTurn.canPlayerUndo("p1", isMultiplayer = true))
        assertTrue(anyTurn.canPlayerUndo("p2", isMultiplayer = true))

        // Active player's turn only
        val ownTurnOnly = GameReducer.reduce(
            MatchState("init", emptyList(), "", cards = emptyList()),
            GameAction.StartMatch(
                matchId = "undo-rules-2",
                players = base.players,
                initialCards = base.cards,
                isMultiplayerMatch = true,
                startingPlayerId = "p1",
                allowUndo = true,
                allowUndoDuringOtherTurns = false
            )
        )
        assertTrue(ownTurnOnly.canPlayerUndo("p1", isMultiplayer = true))
        assertFalse(ownTurnOnly.canPlayerUndo("p2", isMultiplayer = true))

        // After advancing turn to p2, p2 can undo and p1 cannot
        val p2Turn = GameReducer.reduce(ownTurnOnly, GameAction.AdvancePhase(passTurn = true))
        assertEquals("p2", p2Turn.activePlayerId)
        assertFalse(p2Turn.canPlayerUndo("p1", isMultiplayer = true))
        assertTrue(p2Turn.canPlayerUndo("p2", isMultiplayer = true))

        // Undos disabled in multiplayer, still allowed in solo
        val disabled = ownTurnOnly.copy(allowUndo = false)
        assertFalse(disabled.canPlayerUndo("p1", isMultiplayer = true))
        assertFalse(disabled.canPlayerUndo("p2", isMultiplayer = true))
        assertTrue(disabled.canPlayerUndo("p1", isMultiplayer = false))
    }

    @Test
    fun oracleDatabaseFreshnessCheck_detectsEmptyOutdatedAndCurrentCatalogs() {
        val remote = ScryfallBulkDataDto(
            jsonlDownloadUri = "https://data.scryfall.io/oracle-cards/oracle-cards-20261126.jsonl.gz",
            compressedSize = 18_000_000L,
            updatedAt = "2026-11-26T10:04:12.000+00:00"
        )

        // Empty DB always requires sync even if timestamp somehow matches
        assertFalse(
            ScryfallOracleSyncer.isLocalDatabaseUpToDate(
                localCardCount = 0,
                lastSyncedUpdatedAt = remote.updatedAt,
                lastSyncedDownloadUri = remote.jsonlDownloadUri,
                remoteMetadata = remote
            )
        )

        // Populated DB with no recorded timestamp requires sync once to establish baseline
        assertFalse(
            ScryfallOracleSyncer.isLocalDatabaseUpToDate(
                localCardCount = 34_000,
                lastSyncedUpdatedAt = null,
                lastSyncedDownloadUri = null,
                remoteMetadata = remote
            )
        )

        // Populated DB with older timestamp requires update
        assertFalse(
            ScryfallOracleSyncer.isLocalDatabaseUpToDate(
                localCardCount = 34_000,
                lastSyncedUpdatedAt = "2026-11-25T10:04:12.000+00:00",
                lastSyncedDownloadUri = "https://data.scryfall.io/oracle-cards/oracle-cards-20261125.jsonl.gz",
                remoteMetadata = remote
            )
        )

        // Populated DB with matching updatedAt is up to date (skips download)
        assertTrue(
            ScryfallOracleSyncer.isLocalDatabaseUpToDate(
                localCardCount = 34_000,
                lastSyncedUpdatedAt = "2026-11-26T10:04:12.000+00:00",
                lastSyncedDownloadUri = remote.jsonlDownloadUri,
                remoteMetadata = remote
            )
        )

        // Fallback to download URI when updatedAt is omitted
        val remoteNoTs = remote.copy(updatedAt = null)
        assertTrue(
            ScryfallOracleSyncer.isLocalDatabaseUpToDate(
                localCardCount = 34_000,
                lastSyncedUpdatedAt = null,
                lastSyncedDownloadUri = remote.jsonlDownloadUri,
                remoteMetadata = remoteNoTs
            )
        )
        assertFalse(
            ScryfallOracleSyncer.isLocalDatabaseUpToDate(
                localCardCount = 34_000,
                lastSyncedUpdatedAt = null,
                lastSyncedDownloadUri = "https://data.scryfall.io/oracle-cards/old.jsonl.gz",
                remoteMetadata = remoteNoTs
            )
        )
    }

    @Test
    fun privateDrawActionLog_showsDrawnCardNameOnlyToDrawingPlayer() {
        val players = listOf(
            PlayerState(playerId = "p1", name = "Alice", life = 40),
            PlayerState(playerId = "p2", name = "Bob", life = 40)
        )
        val initialCards = listOf(
            CardInstance(
                instanceId = "c1",
                oracleId = "o1",
                name = "Sol Ring",
                typeLine = "Artifact",
                ownerId = "p1",
                controllerId = "p1",
                zone = GameZone.LIBRARY
            ),
            CardInstance(
                instanceId = "c2",
                oracleId = "o2",
                name = "Rhystic Study",
                typeLine = "Enchantment",
                ownerId = "p1",
                controllerId = "p1",
                zone = GameZone.LIBRARY
            ),
            CardInstance(
                instanceId = "c3",
                oracleId = "o3",
                name = "Cyclonic Rift",
                typeLine = "Instant",
                ownerId = "p1",
                controllerId = "p1",
                zone = GameZone.LIBRARY
            ),
            CardInstance(
                instanceId = "c4",
                oracleId = "o4",
                name = "Arcane Signet",
                typeLine = "Artifact",
                ownerId = "p1",
                controllerId = "p1",
                zone = GameZone.LIBRARY
            )
        )
        var state = MatchState(
            matchId = "private-draw-log-test",
            players = players,
            activePlayerId = "p1",
            cards = initialCards
        )

        // 1. Drawing a single card reveals the card name only to p1
        state = GameReducer.reduce(state, GameAction.DrawCard(playerId = "p1", count = 1, timestamp = 1_000L))
        val singleDrawLog = state.actionLog.last()
        assertEquals("Drew 1 card", singleDrawLog.message)
        assertTrue(singleDrawLog.mentionedCards.isEmpty())
        assertTrue(singleDrawLog.hasPrivateDetailsFor("p1"))
        assertFalse(singleDrawLog.hasPrivateDetailsFor("p2"))
        assertEquals("Drew Sol Ring", singleDrawLog.visibleMessageFor("p1"))
        assertEquals("Drew 1 card", singleDrawLog.visibleMessageFor("p2"))
        assertEquals(listOf("Sol Ring"), singleDrawLog.visibleMentionedCardsFor("p1").map { it.name })
        assertTrue(singleDrawLog.visibleMentionedCardsFor("p2").isEmpty())

        // 2. Drawing multiple cards reveals both names only to p1
        state = GameReducer.reduce(state, GameAction.DrawCard(playerId = "p1", count = 2, timestamp = 2_000L))
        val multiDrawLog = state.actionLog.last()
        assertEquals("Drew 2 cards", multiDrawLog.message)
        assertTrue(multiDrawLog.mentionedCards.isEmpty())
        assertEquals("Drew 2 cards: Rhystic Study, Cyclonic Rift", multiDrawLog.visibleMessageFor("p1"))
        assertEquals("Drew 2 cards", multiDrawLog.visibleMessageFor("p2"))
        assertEquals(
            listOf("Rhystic Study", "Cyclonic Rift"),
            multiDrawLog.visibleMentionedCardsFor("p1").map { it.name }
        )
        assertTrue(multiDrawLog.visibleMentionedCardsFor("p2").isEmpty())

        // 3. Direct MoveCard from LIBRARY -> HAND also keeps card name private to p1
        state = GameReducer.reduce(
            state,
            GameAction.MoveCard(instanceId = "c4", targetZone = GameZone.HAND, timestamp = 3_000L)
        )
        val moveDrawLog = state.actionLog.last()
        assertFalse(moveDrawLog.message.contains("Arcane Signet"))
        assertTrue(moveDrawLog.mentionedCards.isEmpty())
        assertTrue(moveDrawLog.visibleMessageFor("p1").contains("Arcane Signet"))
        assertFalse(moveDrawLog.visibleMessageFor("p2").contains("Arcane Signet"))
        assertEquals(listOf("Arcane Signet"), moveDrawLog.visibleMentionedCardsFor("p1").map { it.name })
        assertTrue(moveDrawLog.visibleMentionedCardsFor("p2").isEmpty())

        // 4. Network serialization preserves private draw metadata across synced snapshots
        val snapshot = NetworkEnvelope.StateSnapshot(matchState = state, seq = 3L)
        val decoded = NetworkEnvelopeCodec.decodeFromBase64Gzip(
            NetworkEnvelopeCodec.encodeToBase64Gzip(snapshot)
        ) as NetworkEnvelope.StateSnapshot
        val decodedDrawLog = decoded.matchState.actionLog.first()
        assertEquals("Drew Sol Ring", decodedDrawLog.visibleMessageFor("p1"))
        assertEquals("Drew 1 card", decodedDrawLog.visibleMessageFor("p2"))
    }

    @Test
    fun mqtt311Codec_roundTripsPublishRetainedMultiByteLengthAndFragmentedFrames() {
        val codec = com.omnislate.app.data.network.Mqtt311Codec
        val connectBytes = codec.encodeConnect("os_test_123", keepAliveSeconds = 30)
        assertEquals(0x10, connectBytes[0].toInt() and 0xFF)

        val subBytes = codec.encodeSubscribe(7, listOf("omnislate/v1/fc/abc123/inbox", "omnislate/v1/fc/abc123/fr/+"))
        assertEquals(0x82, subBytes[0].toInt() and 0xFF)

        // Small retained friend-request publish
        val smallTopic = "omnislate/v1/fc/bob123/fr/alice1"
        val smallPayload = """{"type":"FRIEND_REQUEST","senderCode":"ALICE1"}""".toByteArray(Charsets.UTF_8)
        val retainedFrame = codec.encodePublish(smallTopic, smallPayload, retain = true)

        // Large 22 KB snapshot publish (forces 3-byte MQTT Remaining Length varint)
        val largeTopic = "omnislate/v1/rm/room_test"
        val largePayload = "X".repeat(22_000).toByteArray(Charsets.UTF_8)
        val largeFrame = codec.encodePublish(largeTopic, largePayload, retain = false)

        // Combine CONNACK + retained PUBLISH + large PUBLISH + PINGRESP into one stream and feed in odd 137-byte chunks
        val connAck = byteArrayOf(0x20, 0x02, 0x00, 0x00)
        val pingResp = byteArrayOf(0xD0.toByte(), 0x00)
        val combined = connAck + retainedFrame + largeFrame + pingResp

        val decoder = com.omnislate.app.data.network.Mqtt311Codec.StreamDecoder()
        val decoded = mutableListOf<com.omnislate.app.data.network.Mqtt311Codec.DecodedPacket>()
        var idx = 0
        while (idx < combined.size) {
            val end = minOf(idx + 137, combined.size)
            decoded += decoder.appendAndDecode(combined.copyOfRange(idx, end))
            idx = end
        }

        assertEquals(4, decoded.size)
        assertTrue(decoded[0] is com.omnislate.app.data.network.Mqtt311Codec.DecodedPacket.ConnAck)
        assertEquals(0, (decoded[0] as com.omnislate.app.data.network.Mqtt311Codec.DecodedPacket.ConnAck).returnCode)

        val pub1 = (decoded[1] as com.omnislate.app.data.network.Mqtt311Codec.DecodedPacket.Publish).publish
        assertEquals(smallTopic, pub1.topic)
        assertTrue(pub1.retained)
        assertEquals(String(smallPayload, Charsets.UTF_8), String(pub1.payload, Charsets.UTF_8))

        val pub2 = (decoded[2] as com.omnislate.app.data.network.Mqtt311Codec.DecodedPacket.Publish).publish
        assertEquals(largeTopic, pub2.topic)
        assertFalse(pub2.retained)
        assertEquals(22_000, pub2.payload.size)

        assertTrue(decoded[3] is com.omnislate.app.data.network.Mqtt311Codec.DecodedPacket.PingResp)
    }

    @Test
    fun friendsRepository_preservesRealDisplayNameAgainstPlaceholderOverwrites() {
        val repo = com.omnislate.app.data.persistence.FriendsRepository
        assertTrue(repo.isPlaceholderDisplayName(""))
        assertTrue(repo.isPlaceholderDisplayName("Player"))
        assertTrue(repo.isPlaceholderDisplayName("Player 1"))
        assertTrue(repo.isPlaceholderDisplayName("Player (K7M9P2)"))
        assertTrue(repo.isPlaceholderDisplayName("Friend K7M9P2"))
        assertFalse(repo.isPlaceholderDisplayName("Alex"))

        // Real saved name must never be overwritten by generic placeholders
        assertEquals("Alex", repo.pickBetterDisplayName("Alex", "Player 1", "Friend K7M9P2"))
        assertEquals("Alex", repo.pickBetterDisplayName("Alex", "Player", "Friend K7M9P2"))
        assertEquals("Alex", repo.pickBetterDisplayName("Alex", "Player (K7M9P2)", "Friend K7M9P2"))
        assertEquals("Alex", repo.pickBetterDisplayName("Alex", "", "Friend K7M9P2"))

        // Real incoming name upgrades a placeholder OR updates to a new real name
        assertEquals("Alex", repo.pickBetterDisplayName("Player (K7M9P2)", "Alex", "Friend K7M9P2"))
        assertEquals("Alex Prime", repo.pickBetterDisplayName("Alex", "Alex Prime", "Friend K7M9P2"))
    }

    @Test
    fun resumeCoordinator_preservesHostRoomAndPreventsDuplicateMatchIdsAcrossLeaveRejoin() {
        val activeMpMatch = buildFourPlayerMatch(cardsPerPlayer = 4)
        val soloMatch = activeMpMatch.copy(isMultiplayerMatch = false)

        // 1. Host room MUST stay alive when guests disconnect during IN_MATCH or a Resume Room
        assertTrue(
            MatchResumeCoordinator.shouldPreserveHostRoomOnGuestDisconnect(
                roomPhase = RoomPhase.IN_MATCH,
                isResumingMatch = false
            )
        )
        assertTrue(
            MatchResumeCoordinator.shouldPreserveHostRoomOnGuestDisconnect(
                roomPhase = RoomPhase.PRE_MATCH,
                isResumingMatch = true
            )
        )
        assertFalse(
            MatchResumeCoordinator.shouldPreserveHostRoomOnGuestDisconnect(
                roomPhase = RoomPhase.PRE_MATCH,
                isResumingMatch = false
            )
        )
        assertFalse(
            MatchResumeCoordinator.shouldPreserveHostRoomOnGuestDisconnect(
                roomPhase = RoomPhase.POST_MATCH,
                isResumingMatch = false
            )
        )

        // 2. Re-launching from an IN_MATCH room (even when isResumingMatch == false for a fresh match)
        //    MUST continue the existing matchId rather than minting a duplicate UUID!
        assertTrue(
            MatchResumeCoordinator.shouldContinueExistingMatchOnLaunch(
                roomPhase = RoomPhase.IN_MATCH,
                isResumingMatch = false,
                activeMatch = activeMpMatch
            )
        )
        assertTrue(
            MatchResumeCoordinator.shouldContinueExistingMatchOnLaunch(
                roomPhase = RoomPhase.PRE_MATCH,
                isResumingMatch = true,
                activeMatch = activeMpMatch
            )
        )
        // POST_MATCH or brand-new PRE_MATCH legitimately starts a new match
        assertFalse(
            MatchResumeCoordinator.shouldContinueExistingMatchOnLaunch(
                roomPhase = RoomPhase.POST_MATCH,
                isResumingMatch = false,
                activeMatch = activeMpMatch
            )
        )
        assertFalse(
            MatchResumeCoordinator.shouldContinueExistingMatchOnLaunch(
                roomPhase = RoomPhase.PRE_MATCH,
                isResumingMatch = false,
                activeMatch = null
            )
        )
        assertFalse(
            MatchResumeCoordinator.shouldContinueExistingMatchOnLaunch(
                roomPhase = RoomPhase.IN_MATCH,
                isResumingMatch = false,
                activeMatch = soloMatch
            )
        )

        // 3. Tapping "Resume Match" on the already-live match reuses the live session directly
        //    instead of tearing down connections or forcing a new room!
        assertEquals(
            SmartResumeLocalAction.RETURN_TO_LIVE_TABLETOP,
            MatchResumeCoordinator.resolveSmartResumeLocalAction(
                requestedMatchId = activeMpMatch.matchId,
                role = MultiplayerRole.HOST,
                roomPhase = RoomPhase.IN_MATCH,
                activeMatchId = activeMpMatch.matchId,
                isResumingMatch = false,
                guestStatus = PeerSeatStatus.IDLE
            )
        )
        assertEquals(
            SmartResumeLocalAction.RETURN_TO_LIVE_TABLETOP,
            MatchResumeCoordinator.resolveSmartResumeLocalAction(
                requestedMatchId = activeMpMatch.matchId,
                role = MultiplayerRole.GUEST,
                roomPhase = RoomPhase.IN_MATCH,
                activeMatchId = activeMpMatch.matchId,
                isResumingMatch = false,
                guestStatus = PeerSeatStatus.CONNECTED
            )
        )
        // Disconnected guest must re-negotiate/reconnect rather than jumping to a stale board
        assertEquals(
            SmartResumeLocalAction.NEGOTIATE_NEW_SESSION,
            MatchResumeCoordinator.resolveSmartResumeLocalAction(
                requestedMatchId = activeMpMatch.matchId,
                role = MultiplayerRole.GUEST,
                roomPhase = RoomPhase.IN_MATCH,
                activeMatchId = activeMpMatch.matchId,
                isResumingMatch = false,
                guestStatus = PeerSeatStatus.DISCONNECTED
            )
        )
        // Host already waiting in the Resume Room for the same match returns to that Resume Room
        assertEquals(
            SmartResumeLocalAction.RETURN_TO_ACTIVE_RESUME_ROOM,
            MatchResumeCoordinator.resolveSmartResumeLocalAction(
                requestedMatchId = activeMpMatch.matchId,
                role = MultiplayerRole.HOST,
                roomPhase = RoomPhase.PRE_MATCH,
                activeMatchId = activeMpMatch.matchId,
                isResumingMatch = true,
                guestStatus = PeerSeatStatus.IDLE
            )
        )
        // Different matchId negotiates a fresh resume session
        assertEquals(
            SmartResumeLocalAction.NEGOTIATE_NEW_SESSION,
            MatchResumeCoordinator.resolveSmartResumeLocalAction(
                requestedMatchId = "other-match",
                role = MultiplayerRole.HOST,
                roomPhase = RoomPhase.IN_MATCH,
                activeMatchId = activeMpMatch.matchId,
                isResumingMatch = false,
                guestStatus = PeerSeatStatus.IDLE
            )
        )
    }
}
