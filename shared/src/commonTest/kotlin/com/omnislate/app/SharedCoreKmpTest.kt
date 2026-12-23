package com.omnislate.app

import com.omnislate.app.data.network.DataChannelChunkCodec
import com.omnislate.app.data.network.IceCandidateDto
import com.omnislate.app.data.network.Mqtt311Codec
import com.omnislate.app.data.network.NetworkEnvelope
import com.omnislate.app.data.network.NetworkEnvelopeCodec
import com.omnislate.app.data.network.SignalingCodec
import com.omnislate.app.data.network.SignalingPayload
import com.omnislate.app.data.persistence.FriendsRepository
import com.omnislate.app.data.persistence.MatchPersistenceRepository
import com.omnislate.app.data.persistence.SavedDeck
import com.omnislate.app.data.remote.SearchResultCache
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameAction
import com.omnislate.app.game.model.GameReducer
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.MatchState
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.platform.PlatformFileStorage
import com.omnislate.app.platform.createTempStorageRoot
import com.omnislate.app.platform.gzipCompress
import com.omnislate.app.platform.gzipDecompress
import com.omnislate.app.ui.session.HostActionReceipts
import com.omnislate.app.ui.session.PendingGuestActions
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SharedCoreKmpTest {

    @Test
    fun gzipAndSignalingCodecRoundTripAcrossPlatforms() {
        val raw = "OmniSlate KMP GZIP payload ".repeat(120).encodeToByteArray()
        val compressed = gzipCompress(raw)
        assertTrue(compressed.size >= 2 && compressed[0] == 0x1F.toByte() && compressed[1] == 0x8B.toByte())
        assertContentEquals(raw, gzipDecompress(compressed))

        val payload = SignalingPayload(
            type = "offer",
            sdp = "v=0\r\no=- 123456 2 IN IP4 127.0.0.1\r\ns=-\r\n",
            candidates = listOf(IceCandidateDto("0", 0, "candidate:1 1 UDP 2122252543 192.168.1.2 54321 typ host")),
            seatPlayerId = "player_2",
            matchId = "match_kmp_1"
        )
        val encoded = SignalingCodec.encode(payload)
        assertTrue(encoded.startsWith(SignalingCodec.CODE_PREFIX))
        assertEquals(payload, SignalingCodec.decode(encoded))
    }

    @Test
    fun networkEnvelopeChunkCodecHandlesLargeCommanderSnapshot() {
        val cards = (1..200).map { i ->
            CardInstance(
                instanceId = "card_$i",
                oracleId = "oracle_$i",
                name = "Test Card Number $i With Long Name For Snapshot Size",
                manaCost = "{2}{U}{R}",
                typeLine = "Creature — Dragon Wizard",
                oracleText = "Flying, haste. Whenever this creature attacks, draw a card and deal 2 damage.",
                ownerId = if (i <= 100) "player_1" else "player_2",
                controllerId = if (i <= 100) "player_1" else "player_2",
                zone = GameZone.LIBRARY
            )
        }
        val state = MatchState(
            matchId = "kmp_chunk_test",
            players = listOf(PlayerState("player_1", "Host", life = 40), PlayerState("player_2", "Guest", life = 40)),
            activePlayerId = "player_1",
            cards = cards,
            isMultiplayerMatch = true
        )
        val envelope = NetworkEnvelope.StateSnapshot(matchState = state, seq = 42L)
        val gz = NetworkEnvelopeCodec.encodeToGzipBytes(envelope)
        val frames = DataChannelChunkCodec.encodeFrames(gz, maxChunkBytes = 1024)
        assertTrue(frames.size > 1)

        val reassembler = DataChannelChunkCodec.Reassembler()
        var reconstructed: ByteArray? = null
        for (frame in frames) {
            reconstructed = reassembler.accept(frame)
        }
        assertNotNull(reconstructed)
        val decoded = NetworkEnvelopeCodec.decodeFromBytes(reconstructed, isGzipped = true)
        assertEquals(envelope, decoded)
    }

    @Test
    fun mqtt311CodecDecodesSplitPublishFrames() {
        val packet = Mqtt311Codec.encodePublish(
            topic = "omnislate/v1/test/room",
            payload = """{"type":"ping","from":"ABC123"}""".encodeToByteArray(),
            retain = true
        )
        val decoder = Mqtt311Codec.StreamDecoder()
        val firstHalf = packet.copyOfRange(0, packet.size / 2)
        val secondHalf = packet.copyOfRange(packet.size / 2, packet.size)

        assertTrue(decoder.appendAndDecode(firstHalf).isEmpty())
        val decoded = decoder.appendAndDecode(secondHalf)
        assertEquals(1, decoded.size)
        val pub = decoded.single() as Mqtt311Codec.DecodedPacket.Publish
        assertEquals("omnislate/v1/test/room", pub.publish.topic)
        assertTrue(pub.publish.retained)
        assertEquals("""{"type":"ping","from":"ABC123"}""", pub.publish.payload.decodeToString())
    }

    @Test
    fun gameReducerPendingActionsAndReceiptsWorkDeterministically() {
        val p1 = PlayerState("player_1", "Host", life = 40)
        val p2 = PlayerState("player_2", "Guest", life = 40)
        val card = CardInstance(
            instanceId = "c1",
            oracleId = "o1",
            name = "Sol Ring",
            typeLine = "Artifact",
            ownerId = "player_2",
            controllerId = "player_2",
            zone = GameZone.BATTLEFIELD
        )
        val initial = MatchState(
            matchId = "sync_test",
            players = listOf(p1, p2),
            activePlayerId = "player_2",
            cards = listOf(card),
            isMultiplayerMatch = true
        )

        val queue = PendingGuestActions()
        val receipts = HostActionReceipts()
        val tapAction = GameAction.TapCard("c1", tapped = true)
        assertTrue(queue.enqueue("act-1", tapAction))
        val predicted = queue.replay(initial)
        assertTrue(predicted.cards.single().isTapped)

        assertTrue(receipts.shouldApply(initial, "player_2", "act-1", tapAction))
        val authoritative = GameReducer.reduce(initial, tapAction)
        receipts.record("player_2", "act-1")
        assertFalse(receipts.shouldApply(authoritative, "player_2", "act-1", tapAction))

        assertTrue(queue.acknowledge("act-1"))
        assertNull(queue.next)
        assertTrue(queue.replay(authoritative).cards.single().isTapped)
    }

    @Test
    fun persistenceRepositoriesAndSearchCacheWorkOnPlatformStorage() = runTest {
        val root = createTempStorageRoot("omnislate_kmp_test")
        val storage = PlatformFileStorage(root)
        val friendsRepo = FriendsRepository(storage)
        val matchRepo = MatchPersistenceRepository(storage)

        val profile = friendsRepo.getOrCreateLocalProfile("Tester")
        assertEquals("Tester", profile.displayName)
        assertTrue(profile.friendCode.length >= 6)

        friendsRepo.addOrUpdateFriend("AB23CD", "Mira")
        assertEquals(1, friendsRepo.listFriends().size)

        val deck = SavedDeck(deckId = "d1", name = "Ur-Dragon", rawContent = "1 The Ur-Dragon", cardCount = 1)
        matchRepo.saveDeck(deck)
        matchRepo.saveLastUsedDeckId("d1")
        assertEquals("d1", matchRepo.loadLastUsedDeckId())
        assertEquals(listOf("Ur-Dragon"), matchRepo.listSavedDecks().map { it.name })

        val cache = SearchResultCache<String>(maxQueries = 2, maxRows = 3)
        cache["a"] = listOf("1", "2")
        cache["b"] = listOf("3")
        assertEquals(listOf("1", "2"), cache["a"]) // Refresh "a" as MRU
        cache["c"] = listOf("4") // Evicts "b"
        assertNull(cache["b"])
        assertEquals(listOf("1", "2"), cache["a"])
        assertEquals(listOf("4"), cache["c"])
    }
}
