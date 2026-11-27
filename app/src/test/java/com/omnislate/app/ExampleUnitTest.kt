package com.omnislate.app

import com.omnislate.app.data.local.CardDao
import com.omnislate.app.data.local.OracleCard
import com.omnislate.app.data.persistence.MatchPersistenceRepository
import com.omnislate.app.data.remote.ScryfallBulkDataDto
import com.omnislate.app.data.remote.ScryfallCardDto
import com.omnislate.app.data.remote.ScryfallOracleSyncer
import com.omnislate.app.domain.deck.DeckParser
import com.omnislate.app.domain.deck.DeckZone
import com.omnislate.app.game.model.BattlefieldRow
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameAction
import com.omnislate.app.game.model.GameReducer
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.MatchState
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.game.model.TurnPhase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

class ExampleUnitTest {

    @Test
    fun scryfallBulkMetadataAndGzipJsonlStream_extractsCardsAndImages() {
        val bulkMetadataJson = """
            {
              "object": "bulk_data",
              "type": "oracle_cards",
              "jsonl_download_uri": "https://data.scryfall.io/oracle-cards/oracle-cards.jsonl.gz",
              "compressed_size": 12345678,
              "updated_at": "2026-11-14T09:00:00.000+00:00"
            }
        """.trimIndent()

        val bulkDto = ScryfallOracleSyncer.defaultJson.decodeFromString<ScryfallBulkDataDto>(bulkMetadataJson)
        assertEquals("https://data.scryfall.io/oracle-cards/oracle-cards.jsonl.gz", bulkDto.jsonlDownloadUri)
        assertEquals(12345678L, bulkDto.compressedSize)

        val sampleJsonLines = """
            {"id":"card-1","oracle_id":"oracle-sol-ring","name":"Sol Ring","mana_cost":"{1}","cmc":1.0,"type_line":"Artifact","oracle_text":"{T}: Add {C}{C}.","image_uris":{"normal":"https://cards.scryfall.io/normal/front/sol-ring.jpg"},"all_parts":[{"id":"part-1","component":"combo_piece","name":"Sol Ring"}]}
            
            {"id":"card-2","oracle_id":"oracle-delver","name":"Delver of Secrets // Insectile Aberration","cmc":1.0,"type_line":"Creature — Human Wizard // Creature — Human Insect","card_faces":[{"name":"Delver of Secrets","mana_cost":"{U}","type_line":"Creature — Human Wizard","oracle_text":"At the beginning of your upkeep, look at the top card of your library.","power":"1","toughness":"1","image_uris":{"normal":"https://cards.scryfall.io/normal/front/delver-front.jpg"}},{"name":"Insectile Aberration","mana_cost":"","type_line":"Creature — Human Insect","oracle_text":"Flying","power":"3","toughness":"2","image_uris":{"normal":"https://cards.scryfall.io/normal/back/delver-back.jpg"}}]}
        """.trimIndent()

        val gzippedBytes = ByteArrayOutputStream().use { byteOut ->
            GZIPOutputStream(byteOut).bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(sampleJsonLines)
            }
            byteOut.toByteArray()
        }

        val cards = GZIPInputStream(ByteArrayInputStream(gzippedBytes))
            .bufferedReader(Charsets.UTF_8)
            .useLines { lines ->
                lines
                    .filter { it.isNotBlank() }
                    .mapNotNull { line ->
                        ScryfallOracleSyncer.defaultJson
                            .decodeFromString<ScryfallCardDto>(line)
                            .toEntity()
                    }
                    .toList()
            }

        assertEquals(2, cards.size)

        val solRing = cards[0]
        assertEquals("oracle-sol-ring", solRing.oracleId)
        assertEquals("Sol Ring", solRing.name)
        assertEquals("https://cards.scryfall.io/normal/front/sol-ring.jpg", solRing.imageUriNormal)
        assertNull(solRing.backImageUri)
        assertNotNull(solRing.allPartsJson)
        assertTrue(solRing.allPartsJson!!.contains("combo_piece"))

        val delver = cards[1]
        assertEquals("oracle-delver", delver.oracleId)
        assertEquals("https://cards.scryfall.io/normal/front/delver-front.jpg", delver.imageUriNormal)
        assertEquals("https://cards.scryfall.io/normal/back/delver-back.jpg", delver.backImageUri)
        assertEquals("1", delver.power)
        assertEquals("1", delver.toughness)
    }

    @Test
    fun deckParser_parsesPlaintextAndCockatriceXml_andFlagsUnrecognized() = runBlocking {
        val fakeDao = FakeCardDao(
            listOf(
                OracleCard(
                    oracleId = "oracle-sol-ring",
                    name = "Sol Ring",
                    manaCost = "{1}",
                    cmc = 1.0,
                    typeLine = "Artifact",
                    oracleText = "{T}: Add {C}{C}.",
                    power = null,
                    toughness = null,
                    imageUriNormal = "https://example.com/sol.jpg",
                    backImageUri = null,
                    allPartsJson = null
                ),
                OracleCard(
                    oracleId = "oracle-bolt",
                    name = "Lightning Bolt",
                    manaCost = "{R}",
                    cmc = 1.0,
                    typeLine = "Instant",
                    oracleText = "Lightning Bolt deals 3 damage to any target.",
                    power = null,
                    toughness = null,
                    imageUriNormal = "https://example.com/bolt.jpg",
                    backImageUri = null,
                    allPartsJson = null
                ),
                OracleCard(
                    oracleId = "oracle-negate",
                    name = "Negate",
                    manaCost = "{1}{U}",
                    cmc = 2.0,
                    typeLine = "Instant",
                    oracleText = "Counter target noncreature spell.",
                    power = null,
                    toughness = null,
                    imageUriNormal = "https://example.com/negate.jpg",
                    backImageUri = null,
                    allPartsJson = null
                )
            )
        )
        val parser = DeckParser(fakeDao)

        val plaintextResult = parser.parse(
            """
            1 Sol Ring
            4 Lightning Bolt
            1 Totally Fake Card

            Sideboard
            2 Negate
            """.trimIndent()
        )
        assertEquals(5, plaintextResult.mainboardCount)
        assertEquals(2, plaintextResult.sideboardCount)
        assertEquals(listOf("Totally Fake Card"), plaintextResult.unrecognizedNames)

        val xmlResult = parser.parse(
            """
            <cockatrice_deck version="1">
                <deckname>My XML Deck</deckname>
                <zone name="main">
                    <card number="1" name="Sol Ring"/>
                    <card number="4" name="Lightning Bolt"/>
                </zone>
                <zone name="sideboard">
                    <card number="2" name="Negate"/>
                    <card number="1" name="Unknown Sideboard Card"/>
                </zone>
            </cockatrice_deck>
            """.trimIndent()
        )
        assertEquals("My XML Deck", xmlResult.deckName)
        assertEquals(com.omnislate.app.domain.deck.DeckFormat.COCKATRICE_XML, xmlResult.detectedFormat)
        assertEquals(5, xmlResult.mainboardCount)
        assertEquals(2, xmlResult.sideboardCount)
        assertEquals(1, xmlResult.unrecognizedCards.size)
        assertEquals("Unknown Sideboard Card", xmlResult.unrecognizedCards.first().name)
        assertEquals(DeckZone.SIDEBOARD, xmlResult.unrecognizedCards.first().zone)

        // Verify MTGO .dek XML format
        val mtgoResult = parser.parse(
            """
            <Deck Name="MTGO Burn">
                <Cards CatID="1" Quantity="1" Sideboard="false" Name="Sol Ring" />
                <Cards CatID="2" Quantity="4" Sideboard="false" Name="Lightning Bolt" />
                <Cards CatID="3" Quantity="2" Sideboard="true" Name="Negate" />
            </Deck>
            """.trimIndent()
        )
        assertEquals("MTGO Burn", mtgoResult.deckName)
        assertEquals(com.omnislate.app.domain.deck.DeckFormat.MTGO_XML, mtgoResult.detectedFormat)
        assertEquals(5, mtgoResult.mainboardCount)
        assertEquals(2, mtgoResult.sideboardCount)

        // Verify Magic Workstation (.mwDeck) format + Archidekt/Moxfield tags
        val mwResult = parser.parse(
            """
            // NAME: MWS Classic
            1 [CMM] Sol Ring *CMDR*
            4 [LEA] Lightning Bolt *F* ^Have,#37d67a^
            SB: 2 [MOM] Negate #Counter
            """.trimIndent()
        )
        assertEquals("MWS Classic", mwResult.deckName)
        assertEquals(com.omnislate.app.domain.deck.DeckFormat.MWDECK, mwResult.detectedFormat)
        assertEquals(1, mwResult.commanderCount)
        assertEquals(4, mwResult.mainboardCount)
        assertEquals(2, mwResult.sideboardCount)

        // Verify JSON deck format
        val jsonResult = parser.parse(
            """
            {
              "name": "Moxfield JSON",
              "commanders": [{"quantity": 1, "name": "Sol Ring"}],
              "mainboard": [{"quantity": 4, "name": "Lightning Bolt"}],
              "sideboard": [{"quantity": 2, "name": "Negate"}]
            }
            """.trimIndent()
        )
        assertEquals("Moxfield JSON", jsonResult.deckName)
        assertEquals(com.omnislate.app.domain.deck.DeckFormat.JSON, jsonResult.detectedFormat)
        assertEquals(1, jsonResult.commanderCount)
        assertEquals(4, jsonResult.mainboardCount)
        assertEquals(2, jsonResult.sideboardCount)

        // Verify CSV deck format (ManaBox / Archidekt CSV)
        val csvResult = parser.parse(
            """
            Quantity,Name,Set,Zone
            1,Sol Ring,CMM,Commander
            4,"Lightning Bolt",2X2,Mainboard
            2,Negate,MOM,Sideboard
            """.trimIndent()
        )
        assertEquals(com.omnislate.app.domain.deck.DeckFormat.CSV, csvResult.detectedFormat)
        assertEquals(1, csvResult.commanderCount)
        assertEquals(4, csvResult.mainboardCount)
        assertEquals(2, csvResult.sideboardCount)
    }

    @Test
    fun gameReducer_assignsRowsResetsOnZoneLeaveAndPersistsMatchState() = runBlocking {
        val p1 = PlayerState(playerId = "p1", name = "Alice", life = 40)
        val p2 = PlayerState(playerId = "p2", name = "Bob", life = 40)

        val creatureCard = CardInstance(
            instanceId = "c1",
            oracleId = "o1",
            name = "Grizzly Bears",
            typeLine = "Creature — Bear",
            power = "2",
            toughness = "2",
            ownerId = "p1",
            controllerId = "p1",
            zone = GameZone.HAND
        )
        val landCard = CardInstance(
            instanceId = "c2",
            oracleId = "o2",
            name = "Forest",
            typeLine = "Basic Land — Forest",
            ownerId = "p1",
            controllerId = "p1",
            zone = GameZone.HAND
        )

        var state = MatchState(
            matchId = "test_match_1",
            players = listOf(p1, p2),
            activePlayerId = "p1",
            currentPhase = TurnPhase.MAIN_1,
            turnNumber = 1,
            cards = listOf(creatureCard, landCard)
        )

        // Move Creature and Land onto Battlefield -> Creature to FRONTLINE, Land to BACKLINE
        state = GameReducer.reduce(state, GameAction.MoveCard(instanceId = "c1", targetZone = GameZone.BATTLEFIELD))
        state = GameReducer.reduce(state, GameAction.MoveCard(instanceId = "c2", targetZone = GameZone.BATTLEFIELD))

        val boardCreature = state.cards.first { it.instanceId == "c1" }
        val boardLand = state.cards.first { it.instanceId == "c2" }
        assertEquals(BattlefieldRow.FRONTLINE, boardCreature.row)
        assertEquals(BattlefieldRow.BACKLINE, boardLand.row)

        // Add targeting arrow from Creature to Opponent Player and to Land
        state = GameReducer.reduce(
            state,
            GameAction.AddArrow(arrowId = "a1", sourceCardId = "c1", targetId = "PLAYER_p2")
        )
        state = GameReducer.reduce(
            state,
            GameAction.AddArrow(arrowId = "a2", sourceCardId = "c1", targetId = "c2")
        )
        assertEquals(2, state.arrows.size)

        // Advancing phase automatically clears all targeting arrows
        state = GameReducer.reduce(state, GameAction.AdvancePhase(passTurn = false))
        assertTrue(state.arrows.isEmpty())

        // Re-add an arrow and verify moving Creature to Graveyard also auto-removes attached arrows
        state = GameReducer.reduce(
            state,
            GameAction.AddArrow(arrowId = "a3", sourceCardId = "c1", targetId = "PLAYER_p2")
        )
        assertEquals(1, state.arrows.size)

        // Tap and add +1/+1 counter to Creature
        state = GameReducer.reduce(state, GameAction.TapCard(instanceId = "c1"))
        state = GameReducer.reduce(state, GameAction.ModifyCounter(instanceId = "c1", counterType = "+1/+1", delta = 2))
        val buffedCreature = state.cards.first { it.instanceId == "c1" }
        assertTrue(buffedCreature.isTapped)
        assertEquals(2, buffedCreature.plusOneCounters)

        // Move Creature to Graveyard -> resets tap, counters, and auto-removes attached arrows
        state = GameReducer.reduce(state, GameAction.MoveCard(instanceId = "c1", targetZone = GameZone.GRAVEYARD))
        val gyCreature = state.cards.first { it.instanceId == "c1" }
        assertEquals(GameZone.GRAVEYARD, gyCreature.zone)
        assertFalse(gyCreature.isTapped)
        assertTrue(gyCreature.counters.isEmpty())
        assertTrue(state.arrows.isEmpty())

        // Verify StartMatch always starts with 0 cards on BATTLEFIELD/GRAVEYARD/EXILE/STACK, Commander in COMMAND, Sideboard in SIDEBOARD, and 7 in HAND
        val initialPool = (1..12).map { idx ->
            CardInstance(
                instanceId = "init_$idx",
                oracleId = "o_$idx",
                name = "Card $idx",
                typeLine = "Creature",
                ownerId = "p1",
                controllerId = "p1",
                zone = when (idx) {
                    1 -> GameZone.COMMAND
                    2, 3 -> GameZone.SIDEBOARD
                    else -> GameZone.BATTLEFIELD
                }
            )
        }
        var cleanStart = GameReducer.reduce(
            state,
            GameAction.StartMatch(
                matchId = "clean_match",
                players = listOf(p1, p2),
                initialCards = initialPool,
                startingHandSize = 7
            )
        )
        assertEquals(1, cleanStart.turnNumber)
        assertEquals(0, cleanStart.cards.count { it.zone == GameZone.BATTLEFIELD })
        assertEquals(0, cleanStart.cards.count { it.zone == GameZone.GRAVEYARD })
        assertEquals(1, cleanStart.cards.count { it.zone == GameZone.COMMAND })
        assertEquals(2, cleanStart.cards.count { it.zone == GameZone.SIDEBOARD })
        assertEquals(7, cleanStart.cards.count { it.zone == GameZone.HAND })
        assertEquals(2, cleanStart.cards.count { it.zone == GameZone.LIBRARY })

        // Tutor a card from LIBRARY onto BATTLEFIELD tapped and shuffle atomically
        val tutoredCardId = cleanStart.cards.first { it.zone == GameZone.LIBRARY }.instanceId
        cleanStart = GameReducer.reduce(
            cleanStart,
            GameAction.MoveCardAndShuffle(
                cardId = tutoredCardId,
                targetZone = GameZone.BATTLEFIELD,
                enterTapped = true
            )
        )
        val tutoredCard = cleanStart.cards.first { it.instanceId == tutoredCardId }
        assertEquals(GameZone.BATTLEFIELD, tutoredCard.zone)
        assertTrue(tutoredCard.isTapped)
        assertEquals(1, cleanStart.cards.count { it.zone == GameZone.LIBRARY })

        // Test MatchPersistenceRepository save/load/list/delete
        val tempDir = Files.createTempDirectory("arena_saves_test").toFile()
        try {
            val repo = MatchPersistenceRepository(tempDir)
            repo.saveMatch(state)

            val summaries = repo.listSavedMatches()
            assertEquals(1, summaries.size)
            assertEquals("test_match_1", summaries.first().matchId)

            val loaded = repo.loadMatch("test_match_1")
            assertNotNull(loaded)
            assertEquals(state.matchId, loaded!!.matchId)
            assertEquals(2, loaded.cards.size)

            repo.deleteMatch("test_match_1")
            assertTrue(repo.listSavedMatches().isEmpty())
        } finally {
            tempDir.deleteRecursively()
        }

        // Verify mana symbol parser extracts standard, generic, tap, and hybrid pips
        assertEquals(
            listOf("G", "W", "U", "B"),
            com.omnislate.app.ui.parseManaSymbols("{G}{W}{U}{B}")
        )
        assertEquals(
            listOf("2", "G/U", "T"),
            com.omnislate.app.ui.parseManaSymbols("{2}{G/U}: {T}")
        )

        // Verify backline partitioning splits Lands to one side (sorted) and non-Lands to the other side
        val backlineMix = listOf(
            CardInstance(instanceId = "b1", oracleId = "o1", name = "Sol Ring", typeLine = "Artifact", ownerId = "p1", controllerId = "p1", zone = GameZone.BATTLEFIELD),
            CardInstance(instanceId = "b2", oracleId = "o2", name = "Island", typeLine = "Basic Land — Island", ownerId = "p1", controllerId = "p1", zone = GameZone.BATTLEFIELD),
            CardInstance(instanceId = "b3", oracleId = "o3", name = "Arcane Signet", typeLine = "Artifact", ownerId = "p1", controllerId = "p1", zone = GameZone.BATTLEFIELD),
            CardInstance(instanceId = "b4", oracleId = "o4", name = "Command Tower", typeLine = "Land", ownerId = "p1", controllerId = "p1", zone = GameZone.BATTLEFIELD)
        )
        val (lands, others) = com.omnislate.app.ui.partitionBacklineCards(backlineMix)
        assertEquals(listOf("Command Tower", "Island"), lands.map { it.name })
        assertEquals(listOf("Arcane Signet", "Sol Ring"), others.map { it.name })

        // Verify RollDie and actionLog record player attribution and dice/coin outcomes
        cleanStart = GameReducer.reduce(
            cleanStart,
            GameAction.RollDie(playerId = "p1", sides = 20, result = 19)
        )
        cleanStart = GameReducer.reduce(
            cleanStart,
            GameAction.RollDie(playerId = "p2", sides = 2, result = 1)
        )
        assertTrue(cleanStart.actionLog.any { it.actorName == "Alice" && it.message == "Rolled d20 → 19" })
        assertTrue(cleanStart.actionLog.any { it.actorName == "Bob" && it.message == "Flipped a coin → HEADS" })
    }

    @Test
    fun webrtcSignalingAndNetworkEnvelope_roundTripsAndHandlesJoinSeat() {
        val offerPayload = com.omnislate.app.data.network.SignalingPayload(
            type = "offer",
            sdp = "v=0\r\no=- 12345 2 IN IP4 127.0.0.1\r\ns=-\r\n",
            candidates = listOf(
                com.omnislate.app.data.network.IceCandidateDto(
                    sdpMid = "0",
                    sdpMLineIndex = 0,
                    sdp = "candidate:1 1 UDP 2122252543 192.168.1.50 54321 typ host"
                )
            ),
            seatPlayerId = "opponent_1",
            matchId = "match_42"
        )

        val encodedOffer = com.omnislate.app.data.network.SignalingCodec.encode(offerPayload)
        assertTrue(encodedOffer.startsWith(com.omnislate.app.data.network.SignalingCodec.CODE_PREFIX))

        val decodedOffer = com.omnislate.app.data.network.SignalingCodec.decode(encodedOffer)
        assertEquals(offerPayload, decodedOffer)

        // Verify JoinSeat action + NetworkEnvelope GZIP wire round-trip
        val guestDeckCards = (1..10).map { idx ->
            CardInstance(
                instanceId = "guest_c_$idx",
                oracleId = "o_$idx",
                name = "Guest Card $idx",
                typeLine = "Creature",
                ownerId = "opponent_1",
                controllerId = "opponent_1",
                zone = if (idx == 1) GameZone.COMMAND else GameZone.LIBRARY
            )
        }
        val joinAction = GameAction.JoinSeat(
            playerId = "opponent_1",
            playerName = "Guest Bob",
            deckCards = guestDeckCards,
            startingLife = 40,
            startingHandSize = 7,
            randomSeed = 99L
        )

        val reqBytes = com.omnislate.app.data.network.NetworkEnvelopeCodec.encodeToGzipBytes(
            com.omnislate.app.data.network.NetworkEnvelope.ActionRequest(
                senderPlayerId = "opponent_1",
                action = joinAction
            )
        )
        val decodedReq = com.omnislate.app.data.network.NetworkEnvelopeCodec.decodeFromBytes(
            bytes = reqBytes,
            isGzipped = true
        ) as com.omnislate.app.data.network.NetworkEnvelope.ActionRequest
        assertEquals("opponent_1", decodedReq.senderPlayerId)

        val initialHostState = MatchState(
            matchId = "match_42",
            players = listOf(
                PlayerState(playerId = "player_1", name = "Host Alice", life = 40),
                PlayerState(playerId = "opponent_1", name = "Seat 2", life = 40)
            ),
            activePlayerId = "player_1",
            cards = emptyList()
        )
        val afterJoinState = GameReducer.reduce(initialHostState, decodedReq.action)
        assertEquals("Guest Bob", afterJoinState.playerById("opponent_1")?.name)
        assertEquals(
            1,
            afterJoinState.cardsInZone("opponent_1", GameZone.COMMAND).size
        )
        assertEquals(
            7,
            afterJoinState.cardsInZone("opponent_1", GameZone.HAND).size
        )
        assertEquals(
            2,
            afterJoinState.cardsInZone("opponent_1", GameZone.LIBRARY).size
        )

        val snapBytes = com.omnislate.app.data.network.NetworkEnvelopeCodec.encodeToGzipBytes(
            com.omnislate.app.data.network.NetworkEnvelope.StateSnapshot(afterJoinState)
        )
        val decodedSnap = com.omnislate.app.data.network.NetworkEnvelopeCodec.decodeFromBytes(
            bytes = snapBytes,
            isGzipped = true
        ) as com.omnislate.app.data.network.NetworkEnvelope.StateSnapshot
        assertEquals("match_42", decodedSnap.matchState.matchId)
        assertEquals(10, decodedSnap.matchState.cards.size)

        // Verify FriendsRepository creates persistent 6-char code and stores Friends List
        val tempDir = Files.createTempDirectory("arena_friends_test").toFile()
        try {
            runBlocking {
                val friendsRepo = com.omnislate.app.data.persistence.FriendsRepository(tempDir)
                val profile = friendsRepo.getOrCreateLocalProfile("Alice")
                assertEquals(6, profile.friendCode.length)
                assertEquals("Alice", profile.displayName)

                val added = friendsRepo.addOrUpdateFriend("k7m-9p2", "Bob", "192.168.1.25")
                assertEquals(1, added.size)
                assertEquals("K7M9P2", added.first().friendCode)
                assertEquals("Bob", added.first().displayName)
                assertEquals("192.168.1.25", added.first().lastKnownLanIp)
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun cockatriceSqlFilterAndDeckSerializer_buildsParameterizedQueriesAndRoundTripsCod() = runBlocking {
        val atraxa = OracleCard(
            oracleId = "oracle-atraxa",
            name = "Atraxa, Praetors' Voice",
            manaCost = "{G}{W}{U}{B}",
            cmc = 4.0,
            typeLine = "Legendary Creature — Phyrexian Angel Horror",
            oracleText = "Flying, vigilance, deathtouch, lifelink",
            power = "4",
            toughness = "4",
            imageUriNormal = null,
            backImageUri = null,
            allPartsJson = null
        )
        val solRing = OracleCard(
            oracleId = "oracle-sol-ring",
            name = "Sol Ring",
            manaCost = "{1}",
            cmc = 1.0,
            typeLine = "Artifact",
            oracleText = "{T}: Add {C}{C}.",
            power = null,
            toughness = null,
            imageUriNormal = null,
            backImageUri = null,
            allPartsJson = null
        )
        val negate = OracleCard(
            oracleId = "oracle-negate",
            name = "Negate",
            manaCost = "{1}{U}",
            cmc = 2.0,
            typeLine = "Instant",
            oracleText = "Counter target noncreature spell.",
            power = null,
            toughness = null,
            imageUriNormal = null,
            backImageUri = null,
            allPartsJson = null
        )

        val filter = com.omnislate.app.domain.deck.CardSearchFilter(
            nameQuery = "Atraxa",
            oracleTextQuery = "vigilance",
            selectedCardTypes = setOf("Creature"),
            selectedColors = setOf(
                com.omnislate.app.domain.deck.MtgColor.WHITE,
                com.omnislate.app.domain.deck.MtgColor.BLUE
            ),
            colorMode = com.omnislate.app.domain.deck.ColorFilterMode.INCLUDE_ALL,
            exactCmc = 4,
            powerFilter = ">=4",
            legendaryOnly = true
        )
        assertTrue(filter.activeFilterCount >= 6)

        val sqlQuery = com.omnislate.app.domain.deck.OracleSqlQueryBuilder.buildFilteredSearchQuery(filter)
        assertTrue(sqlQuery.sql.contains("SELECT * FROM oracle_cards"))
        assertTrue(sqlQuery.sql.contains("Legendary"))
        assertTrue(sqlQuery.sql.contains("cmc = ?"))

        val editorEntries = listOf(
            com.omnislate.app.domain.deck.DeckEditorEntry(
                name = atraxa.name,
                quantity = 1,
                zone = DeckZone.COMMANDER,
                card = atraxa
            ),
            com.omnislate.app.domain.deck.DeckEditorEntry(
                name = solRing.name,
                quantity = 1,
                zone = DeckZone.MAIN,
                card = solRing
            ),
            com.omnislate.app.domain.deck.DeckEditorEntry(
                name = negate.name,
                quantity = 2,
                zone = DeckZone.SIDEBOARD,
                card = negate
            )
        )

        val codXml = com.omnislate.app.domain.deck.DeckSerializer.toCockatriceXml(
            deckName = "Studio Test Deck",
            entries = editorEntries
        )
        val parser = DeckParser(FakeCardDao(listOf(atraxa, solRing, negate)))
        val reparsed = parser.parse(codXml)

        assertEquals("Studio Test Deck", reparsed.deckName)
        assertEquals(1, reparsed.commanderCount)
        assertEquals(1, reparsed.mainboardCount)
        assertEquals(2, reparsed.sideboardCount)

        // Verify all additional export formats round-trip cleanly through DeckParser
        for (format in com.omnislate.app.domain.deck.DeckExportFormat.entries) {
            val exported = com.omnislate.app.domain.deck.DeckSerializer.export(
                format = format,
                deckName = "Studio Test Deck",
                entries = editorEntries
            )
            val parsedBack = parser.parse(exported)
            assertEquals("Commander count mismatch for $format", 1, parsedBack.commanderCount)
            assertEquals("Mainboard count mismatch for $format", 1, parsedBack.mainboardCount)
            assertEquals("Sideboard count mismatch for $format", 2, parsedBack.sideboardCount)
        }

        // Verify SavedDeck custom cover card fallback & persistence
        val tempRoot = java.nio.file.Files.createTempDirectory("omnislate_cover_test").toFile()
        try {
            val repo = com.omnislate.app.data.persistence.MatchPersistenceRepository(tempRoot)
            val defaultDeck = com.omnislate.app.data.persistence.SavedDeck(
                deckId = "d1",
                name = "Studio Test Deck",
                commanderName = atraxa.name,
                rawContent = codXml,
                commanderImageUri = "https://img.example/cmdr.jpg"
            )
            assertEquals("https://img.example/cmdr.jpg", defaultDeck.effectiveCoverImageUri)

            val customCoverDeck = defaultDeck.copy(
                coverCardName = solRing.name,
                coverCardImageUri = "https://img.example/sol_ring.jpg"
            )
            assertEquals("https://img.example/sol_ring.jpg", customCoverDeck.effectiveCoverImageUri)
            repo.saveDeck(customCoverDeck)
            val loaded = repo.listSavedDecks().first()
            assertEquals(solRing.name, loaded.coverCardName)
            assertEquals("https://img.example/sol_ring.jpg", loaded.effectiveCoverImageUri)

            // Verify UserDeckBackupManager filename sanitization & # @COVER metadata round-trip
            assertEquals(
                "Urza_s Saga _ EDH.txt",
                com.omnislate.app.data.persistence.UserDeckBackupManager.buildDeckFileName(
                    deckName = "Urza:s Saga / EDH",
                    rawContent = "1 Sol Ring"
                )
            )
            assertEquals(
                "Studio Test Deck.cod",
                com.omnislate.app.data.persistence.UserDeckBackupManager.buildDeckFileName(
                    deckName = "Studio Test Deck",
                    rawContent = codXml
                )
            )
            val plainTextWithCover = com.omnislate.app.data.persistence.UserDeckBackupManager.prepareBackupContent(
                customCoverDeck.copy(rawContent = com.omnislate.app.domain.deck.DeckSerializer.toPlaintext("Studio Test Deck", editorEntries))
            )
            val (extractedName, extractedUri) =
                com.omnislate.app.data.persistence.UserDeckBackupManager.extractCoverCardMetadata(plainTextWithCover)
            assertEquals(solRing.name, extractedName)
            assertEquals("https://img.example/sol_ring.jpg", extractedUri)
            val parsedWithCover = parser.parse(plainTextWithCover)
            assertEquals(1, parsedWithCover.commanderCount)
            assertEquals(1, parsedWithCover.mainboardCount)
            assertEquals(2, parsedWithCover.sideboardCount)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun cockatriceBoardMechanics_directPhasesAttachmentsCloneManaAndStacking() {
        val p1 = PlayerState(playerId = "p1", name = "Alice", life = 40)
        val p2 = PlayerState(playerId = "p2", name = "Bob", life = 40)

        val commander = CardInstance(
            instanceId = "cmd_1",
            oracleId = "o_cmd",
            name = "Atraxa, Praetors' Voice",
            typeLine = "Legendary Creature — Phyrexian Angel Horror",
            power = "4",
            toughness = "4",
            ownerId = "p1",
            controllerId = "p1",
            zone = GameZone.COMMAND
        )
        val equipment = CardInstance(
            instanceId = "eq_1",
            oracleId = "o_eq",
            name = "Swiftfoot Boots",
            typeLine = "Artifact — Equipment",
            ownerId = "p1",
            controllerId = "p1",
            zone = GameZone.BATTLEFIELD,
            row = BattlefieldRow.BACKLINE
        )
        val monolith = CardInstance(
            instanceId = "art_1",
            oracleId = "o_mono",
            name = "Basalt Monolith",
            typeLine = "Artifact",
            ownerId = "p1",
            controllerId = "p1",
            zone = GameZone.BATTLEFIELD,
            isTapped = true,
            row = BattlefieldRow.BACKLINE
        )
        val island1 = CardInstance(
            instanceId = "isl_1",
            oracleId = "o_isl",
            name = "Island",
            typeLine = "Basic Land — Island",
            ownerId = "p1",
            controllerId = "p1",
            zone = GameZone.BATTLEFIELD,
            row = BattlefieldRow.BACKLINE
        )
        val island2 = island1.copy(instanceId = "isl_2")
        val islandTapped = island1.copy(instanceId = "isl_3", isTapped = true)

        var state = MatchState(
            matchId = "cockatrice_test",
            players = listOf(p1, p2),
            activePlayerId = "p1",
            currentPhase = TurnPhase.MAIN_1,
            turnNumber = 1,
            cards = listOf(commander, equipment, monolith, island1, island2, islandTapped)
        )

        // 1. Cast Commander to Stack -> increments Commander Cast Count (+2 tax) AND Storm count
        state = GameReducer.reduce(
            state,
            GameAction.MoveCard(instanceId = "cmd_1", targetZone = GameZone.STACK)
        )
        assertEquals(1, state.playerById("p1")?.commanderCastCount)
        assertEquals(2, state.playerById("p1")?.commanderTax)
        assertEquals(1, state.playerById("p1")?.stormCount)

        // Resolve Commander to Battlefield
        state = GameReducer.reduce(
            state,
            GameAction.MoveCard(instanceId = "cmd_1", targetZone = GameZone.BATTLEFIELD)
        )

        // 2. Attach Equipment to Commander & apply temporary +3/+1 pump + annotation
        state = GameReducer.reduce(
            state,
            GameAction.AttachCard(sourceCardId = "eq_1", targetCardId = "cmd_1")
        )
        state = GameReducer.reduce(
            state,
            GameAction.UpdateCardMetadata(
                instanceId = "cmd_1",
                powerModDelta = 3,
                toughnessModDelta = 1,
                setAnnotation = "Hexproof / Haste",
                updateAnnotation = true
            )
        )
        val equippedCmd = state.cards.first { it.instanceId == "cmd_1" }
        val attachedBoots = state.cards.first { it.instanceId == "eq_1" }
        assertEquals("cmd_1", attachedBoots.attachedToCardId)
        assertEquals("7/5", equippedCmd.formattedPowerToughness())
        assertEquals("Hexproof / Haste", equippedCmd.annotation)

        // 3. Smart Battlefield Grouping: 2 untapped Islands stack (x2), 1 tapped Island stays separate,
        //    and Swiftfoot Boots nests under Atraxa!
        val p1Board = state.cardsInZone("p1", GameZone.BATTLEFIELD)
        val frontlineGroups = com.omnislate.app.ui.groupBattlefieldCards(
            laneCards = p1Board.filter { it.row == BattlefieldRow.FRONTLINE },
            allControllerBattlefield = p1Board,
            arrowCardIds = emptySet()
        )
        assertEquals(1, frontlineGroups.size)
        assertEquals("cmd_1", frontlineGroups.first().primaryCard.instanceId)
        assertEquals(listOf("eq_1"), frontlineGroups.first().attachedCards.map { it.instanceId })

        val landGroups = com.omnislate.app.ui.groupBattlefieldCards(
            laneCards = p1Board.filter { it.typeLine.contains("Land", ignoreCase = true) },
            allControllerBattlefield = p1Board,
            arrowCardIds = emptySet()
        )
        assertEquals(2, landGroups.size)
        assertEquals(2, landGroups.first { !it.primaryCard.isTapped }.stackCount)
        assertEquals(1, landGroups.first { it.primaryCard.isTapped }.stackCount)

        // 4. Clone Commander -> creates a token copy on battlefield
        state = GameReducer.reduce(
            state,
            GameAction.CloneCard(sourceCardId = "cmd_1", newInstanceId = "cmd_clone")
        )
        val cloned = state.cards.first { it.instanceId == "cmd_clone" }
        assertTrue(cloned.isToken)
        assertEquals(GameZone.BATTLEFIELD, cloned.zone)
        assertEquals("Copy", cloned.annotation)

        // 5. Lock Basalt Monolith ("Does Not Untap") and verify UntapAll skips it while untapping Island
        state = GameReducer.reduce(
            state,
            GameAction.UpdateCardMetadata(instanceId = "art_1", toggleDoesNotUntap = true)
        )
        state = GameReducer.reduce(state, GameAction.UntapAll(playerId = "p1"))
        assertTrue(state.cards.first { it.instanceId == "art_1" }.isTapped)
        assertFalse(state.cards.first { it.instanceId == "isl_3" }.isTapped)

        // 6. Floating Mana Pool (+/-, lock across phases & turns, manual clear)
        state = GameReducer.reduce(
            state,
            GameAction.UpdateManaPool(playerId = "p1", symbol = "U", delta = 3)
        )
        assertEquals(3, state.playerById("p1")?.totalFloatingMana)
        state = GameReducer.reduce(
            state,
            GameAction.UpdateManaPool(playerId = "p1", symbol = "U", delta = -1)
        )
        assertEquals(2, state.playerById("p1")?.manaPool?.get("U"))

        // Unlocked pool clears on phase jump
        state = GameReducer.reduce(
            state,
            GameAction.AdvancePhase(passTurn = false, targetPhase = TurnPhase.MAIN_2)
        )
        assertEquals(TurnPhase.MAIN_2, state.currentPhase)
        assertEquals(1, state.turnNumber)
        assertEquals(0, state.playerById("p1")?.totalFloatingMana)

        // Locked pool persists across both phase advances and turn passes
        state = GameReducer.reduce(
            state,
            GameAction.UpdateManaPool(playerId = "p1", symbol = "G", delta = 4)
        )
        state = GameReducer.reduce(
            state,
            GameAction.UpdateManaPool(playerId = "p1", toggleLock = true)
        )
        assertEquals(true, state.playerById("p1")?.manaPoolLocked)
        state = GameReducer.reduce(
            state,
            GameAction.AdvancePhase(passTurn = false, targetPhase = TurnPhase.END)
        )
        assertEquals(4, state.playerById("p1")?.manaPool?.get("G"))

        // 7. Passing turn resets temporary P/T mods and Storm count, preserves locked mana & permanent annotation
        state = GameReducer.reduce(state, GameAction.AdvancePhase(passTurn = true))
        assertEquals(2, state.turnNumber)
        assertEquals("p2", state.activePlayerId)
        assertEquals(0, state.playerById("p1")?.stormCount)
        assertEquals(4, state.playerById("p1")?.manaPool?.get("G"))

        // Manual clear still empties a locked pool, and unlocking restores auto-clearing
        state = GameReducer.reduce(
            state,
            GameAction.UpdateManaPool(playerId = "p1", clearAll = true)
        )
        assertEquals(0, state.playerById("p1")?.totalFloatingMana)
        state = GameReducer.reduce(
            state,
            GameAction.UpdateManaPool(playerId = "p1", toggleLock = true)
        )
        assertEquals(false, state.playerById("p1")?.manaPoolLocked)
        val cmdNextTurn = state.cards.first { it.instanceId == "cmd_1" }
        assertEquals("4/4", cmdNextTurn.formattedPowerToughness())
        assertEquals("Hexproof / Haste", cmdNextTurn.annotation)

        // 8. Moving Commander off Battlefield automatically detaches Swiftfoot Boots
        state = GameReducer.reduce(
            state,
            GameAction.MoveCard(instanceId = "cmd_1", targetZone = GameZone.COMMAND)
        )
        assertNull(state.cards.first { it.instanceId == "eq_1" }.attachedToCardId)

        // 9. Network GZIP serialization round-trips new GameAction & MatchState fields cleanly
        val gz = com.omnislate.app.data.network.NetworkEnvelopeCodec.encodeToGzipBytes(
            com.omnislate.app.data.network.NetworkEnvelope.StateSnapshot(state, seq = 7L)
        )
        val decoded = com.omnislate.app.data.network.NetworkEnvelopeCodec.decodeFromBytes(
            bytes = gz,
            isGzipped = true
        ) as com.omnislate.app.data.network.NetworkEnvelope.StateSnapshot
        assertEquals(state.turnNumber, decoded.matchState.turnNumber)
        assertTrue(decoded.matchState.cards.first { it.instanceId == "art_1" }.doesNotUntap)
    }

    @Test
    fun p2pLockdownExileTopAndInspectableLogMentions_enforcesRulesAndPrivacy() {
        val alice = PlayerState(playerId = "p1", name = "Alice", life = 40)
        val bob = PlayerState(playerId = "p2", name = "Bob", life = 40)

        val aliceTop1 = CardInstance(
            instanceId = "a_lib_1",
            oracleId = "o_ragavan",
            name = "Ragavan, Nimble Pilferer",
            manaCost = "{R}",
            typeLine = "Legendary Creature — Monkey Pirate",
            power = "2",
            toughness = "1",
            ownerId = "p1",
            controllerId = "p1",
            zone = GameZone.LIBRARY
        )
        val aliceTop2 = CardInstance(
            instanceId = "a_lib_2",
            oracleId = "o_tutor",
            name = "Demonic Tutor",
            manaCost = "{1}{B}",
            typeLine = "Sorcery",
            ownerId = "p1",
            controllerId = "p1",
            zone = GameZone.LIBRARY
        )
        val aliceTop3 = CardInstance(
            instanceId = "a_lib_3",
            oracleId = "o_bolt",
            name = "Lightning Bolt",
            manaCost = "{R}",
            typeLine = "Instant",
            ownerId = "p1",
            controllerId = "p1",
            zone = GameZone.LIBRARY
        )
        val bobMorph = CardInstance(
            instanceId = "b_morph",
            oracleId = "o_willbender",
            name = "Willbender",
            manaCost = "{1}{U}",
            typeLine = "Creature — Human Wizard",
            power = "1",
            toughness = "2",
            ownerId = "p2",
            controllerId = "p2",
            zone = GameZone.BATTLEFIELD,
            isFaceDown = true
        )
        val bobFaceUpBear = CardInstance(
            instanceId = "b_bear",
            oracleId = "o_bear",
            name = "Grizzly Bears",
            typeLine = "Creature — Bear",
            power = "2",
            toughness = "2",
            ownerId = "p2",
            controllerId = "p2",
            zone = GameZone.BATTLEFIELD
        )

        var state = MatchState(
            matchId = "p2p_lockdown_test",
            players = listOf(alice, bob),
            activePlayerId = "p1",
            currentPhase = TurnPhase.MAIN_1,
            turnNumber = 1,
            cards = listOf(aliceTop1, aliceTop2, aliceTop3, bobMorph, bobFaceUpBear)
        )

        // 1. P2P Authorization: Bob (non-active) cannot advance phases, edit Alice's life, or tap Alice's cards
        assertFalse(
            GameReducer.isActionAuthorized(
                state = state,
                actorPlayerId = "p2",
                action = GameAction.AdvancePhase(passTurn = true),
                isMultiplayer = true
            )
        )
        assertFalse(
            GameReducer.isActionAuthorized(
                state = state,
                actorPlayerId = "p2",
                action = GameAction.UpdateLife(playerId = "p1", delta = -5),
                isMultiplayer = true
            )
        )
        assertFalse(
            GameReducer.isActionAuthorized(
                state = state,
                actorPlayerId = "p1",
                action = GameAction.TapCard(instanceId = "b_bear"),
                isMultiplayer = true
            )
        )
        // Alice CAN clone Bob's face-up creature to her own board, but CANNOT clone Bob's face-down morph!
        assertTrue(
            GameReducer.isActionAuthorized(
                state = state,
                actorPlayerId = "p1",
                action = GameAction.CloneCard(sourceCardId = "b_bear", newInstanceId = "clone_ok", controllerId = "p1"),
                isMultiplayer = true
            )
        )
        assertFalse(
            GameReducer.isActionAuthorized(
                state = state,
                actorPlayerId = "p1",
                action = GameAction.CloneCard(sourceCardId = "b_morph", newInstanceId = "clone_leak", controllerId = "p1"),
                isMultiplayer = true
            )
        )

        // 2. Viewer Identity Masking: Alice cannot see Bob's face-down morph, while Bob can
        assertFalse(bobMorph.canViewerSeeIdentity(viewerPlayerId = "p1", isMultiplayer = true))
        assertTrue(bobMorph.canViewerSeeIdentity(viewerPlayerId = "p2", isMultiplayer = true))
        assertEquals("2/2", bobMorph.formattedPowerToughness())

        // 3. ExileTopCards Face-Up populates inspectable mentionedCards; Face-Down redacts card names & mentionedCards
        state = GameReducer.reduce(
            state,
            GameAction.ExileTopCards(playerId = "p1", count = 1, isFaceDown = false)
        )
        val faceUpExileLog = state.actionLog.last()
        assertTrue(faceUpExileLog.message.contains("Ragavan"))
        assertEquals(listOf("Ragavan, Nimble Pilferer"), faceUpExileLog.mentionedCards.map { it.name })

        state = GameReducer.reduce(
            state,
            GameAction.ExileTopCards(playerId = "p1", count = 1, isFaceDown = true)
        )
        val faceDownExileCard = state.cards.first { it.instanceId == "a_lib_2" }
        assertEquals(GameZone.EXILE, faceDownExileCard.zone)
        assertTrue(faceDownExileCard.isFaceDown)
        assertFalse(faceDownExileCard.canViewerSeeIdentity(viewerPlayerId = "p2", isMultiplayer = true))

        val faceDownExileLog = state.actionLog.last()
        assertFalse(faceDownExileLog.message.contains("Demonic Tutor"))
        assertTrue(faceDownExileLog.mentionedCards.isEmpty())

        // 4. Tutoring from LIBRARY -> HAND masks card name in log (no hidden-zone name leak)
        state = GameReducer.reduce(
            state,
            GameAction.MoveCardAndShuffle(cardId = "a_lib_3", targetZone = GameZone.HAND)
        )
        val tutorLog = state.actionLog.last()
        assertFalse(tutorLog.message.contains("Lightning Bolt"))
        assertTrue(tutorLog.mentionedCards.isEmpty())

        // 5. Playing Lightning Bolt to STACK attaches inspectable LogCardRef
        state = GameReducer.reduce(
            state,
            GameAction.MoveCard(instanceId = "a_lib_3", targetZone = GameZone.STACK)
        )
        val castLog = state.actionLog.last()
        assertTrue(castLog.message.contains("Lightning Bolt"))
        assertEquals(listOf("Lightning Bolt"), castLog.mentionedCards.map { it.name })
    }

    @Test
    fun p2pPart2ShowcasePriorityControlHandshakeAndOwnerRouting() {
        val alice = PlayerState(playerId = "p1", name = "Alice", life = 40)
        val bob = PlayerState(playerId = "p2", name = "Bob", life = 40)

        val aliceHandCard = CardInstance(
            instanceId = "a_fow",
            oracleId = "o_fow",
            name = "Force of Will",
            manaCost = "{3}{U}{U}",
            typeLine = "Instant",
            ownerId = "p1",
            controllerId = "p1",
            zone = GameZone.HAND
        )
        val bobDragon = CardInstance(
            instanceId = "b_dragon",
            oracleId = "o_shivan",
            name = "Shivan Dragon",
            manaCost = "{4}{R}{R}",
            typeLine = "Creature — Dragon",
            power = "5",
            toughness = "5",
            ownerId = "p2",
            controllerId = "p2",
            zone = GameZone.BATTLEFIELD
        )

        var state = MatchState(
            matchId = "p2p_part2_test",
            players = listOf(alice, bob),
            activePlayerId = "p1",
            currentPhase = TurnPhase.MAIN_1,
            turnNumber = 1,
            cards = listOf(aliceHandCard, bobDragon)
        )

        // 1. SetActiveStartingPlayer allowed on Turn 1 in P2P
        assertTrue(
            GameReducer.isActionAuthorized(
                state = state,
                actorPlayerId = "p1",
                action = GameAction.SetActiveStartingPlayer("p2"),
                isMultiplayer = true
            )
        )
        state = GameReducer.reduce(state, GameAction.SetActiveStartingPlayer("p2"))
        assertEquals("p2", state.activePlayerId)

        // 2. Non-active player Alice sends Priority Alert ("In response!")
        assertTrue(
            GameReducer.isActionAuthorized(
                state = state,
                actorPlayerId = "p1",
                action = GameAction.SendPriorityAlert(playerId = "p1"),
                isMultiplayer = true
            )
        )
        state = GameReducer.reduce(state, GameAction.SendPriorityAlert(playerId = "p1"))
        assertNotNull(state.activePriorityAlert)
        assertEquals("Alice", state.activePriorityAlert?.senderName)
        state = GameReducer.reduce(state, GameAction.DismissPriorityAlert())
        assertNull(state.activePriorityAlert)

        // 3. RevealCards showcase stays open until BOTH seats dismiss it
        state = GameReducer.reduce(
            state,
            GameAction.RevealCards(
                playerId = "p1",
                cardInstanceIds = listOf("a_fow"),
                title = "Revealed Card from Hand"
            )
        )
        assertNotNull(state.activeReveal)
        assertEquals(listOf("Force of Will"), state.activeReveal?.cards?.map { it.name })
        assertEquals(listOf("Force of Will"), state.actionLog.last().mentionedCards.map { it.name })

        state = GameReducer.reduce(state, GameAction.DismissReveal("p1"))
        assertNotNull(state.activeReveal) // Still visible for Bob ("p2")
        state = GameReducer.reduce(state, GameAction.DismissReveal("p2"))
        assertNull(state.activeReveal) // Dismissed by all seats!

        // 4. RequestCardControl + RespondControlRequest transfers control to Alice, keeping ownerId = Bob ("p2")
        assertTrue(
            GameReducer.isActionAuthorized(
                state = state,
                actorPlayerId = "p1",
                action = GameAction.RequestCardControl(requesterId = "p1", cardId = "b_dragon"),
                isMultiplayer = true
            )
        )
        state = GameReducer.reduce(
            state,
            GameAction.RequestCardControl(requesterId = "p1", cardId = "b_dragon")
        )
        assertEquals("p1", state.pendingControlRequest?.requesterPlayerId)
        assertEquals("p2", state.pendingControlRequest?.currentControllerId)

        // Alice cannot self-approve her own steal request! Only Bob ("p2") can respond.
        assertFalse(
            GameReducer.isActionAuthorized(
                state = state,
                actorPlayerId = "p1",
                action = GameAction.RespondControlRequest(responderId = "p1", accept = true),
                isMultiplayer = true
            )
        )
        assertTrue(
            GameReducer.isActionAuthorized(
                state = state,
                actorPlayerId = "p2",
                action = GameAction.RespondControlRequest(responderId = "p2", accept = true),
                isMultiplayer = true
            )
        )
        state = GameReducer.reduce(
            state,
            GameAction.RespondControlRequest(responderId = "p2", accept = true)
        )
        assertNull(state.pendingControlRequest)
        val stolenDragon = state.cards.first { it.instanceId == "b_dragon" }
        assertEquals("p1", stolenDragon.controllerId)
        assertEquals("p2", stolenDragon.ownerId)

        // 5. Strict Owner-Zone Routing: When stolen Shivan Dragon dies or bounces, it MUST return to Bob ("p2")!
        state = GameReducer.reduce(
            state,
            GameAction.MoveCard(instanceId = "b_dragon", targetZone = GameZone.GRAVEYARD)
        )
        val deadDragon = state.cards.first { it.instanceId == "b_dragon" }
        assertEquals(GameZone.GRAVEYARD, deadDragon.zone)
        assertEquals("p2", deadDragon.controllerId)
        assertEquals("p2", deadDragon.ownerId)

        // 6. ConcedePlayer records concession in concededPlayerIds
        state = GameReducer.reduce(state, GameAction.ConcedePlayer("p2"))
        assertTrue("p2" in state.concededPlayerIds)

        // 7. PeerPresenceUpdate round-trips over GZIP and StartMatch preserves isMultiplayerMatch flag
        val presenceEnv = com.omnislate.app.data.network.NetworkEnvelope.PeerPresenceUpdate(
            senderPlayerId = "p1",
            matchId = "p2p_part2_test",
            isPresentAtTable = true,
            knownPresentPlayerIds = setOf("p1", "p2")
        )
        val encodedPresence = com.omnislate.app.data.network.NetworkEnvelopeCodec.encodeToBase64Gzip(presenceEnv)
        val decodedPresence = com.omnislate.app.data.network.NetworkEnvelopeCodec.decodeFromBase64Gzip(encodedPresence)
            as com.omnislate.app.data.network.NetworkEnvelope.PeerPresenceUpdate
        assertTrue(decodedPresence.isPresentAtTable)
        assertEquals(setOf("p1", "p2"), decodedPresence.knownPresentPlayerIds)

        val mpStarted = GameReducer.reduce(
            state,
            GameAction.StartMatch(
                matchId = "mp_persist_check",
                players = listOf(alice, bob),
                initialCards = listOf(aliceHandCard, bobDragon),
                isMultiplayerMatch = true
            )
        )
        assertTrue(mpStarted.isMultiplayerMatch)
    }

    @Test
    fun lobbyRoomSummaryWireSyncAndStartingPlayer_computesStatsAndRoundTrips() {
        val samplePool = listOf(
            CardInstance(
                instanceId = "c_cmd",
                oracleId = "o_atraxa",
                name = "Atraxa, Praetors' Voice",
                manaCost = "{G}{W}{U}{B}",
                typeLine = "Legendary Creature — Phyrexian Angel Horror",
                oracleText = "Flying, vigilance, deathtouch, lifelink",
                ownerId = "p2",
                controllerId = "p2",
                zone = GameZone.COMMAND
            ),
            CardInstance(
                instanceId = "c_spell",
                oracleId = "o_swords",
                name = "Swords to Plowshares",
                manaCost = "{W}",
                typeLine = "Instant",
                ownerId = "p2",
                controllerId = "p2",
                zone = GameZone.LIBRARY
            ),
            CardInstance(
                instanceId = "c_rock",
                oracleId = "o_sol",
                name = "Sol Ring",
                manaCost = "{1}",
                typeLine = "Artifact",
                oracleText = "{T}: Add {C}{C}.",
                ownerId = "p2",
                controllerId = "p2",
                zone = GameZone.LIBRARY
            ),
            CardInstance(
                instanceId = "c_land",
                oracleId = "o_tower",
                name = "Command Tower",
                typeLine = "Land",
                oracleText = "{T}: Add one mana of any color in your commander's color identity.",
                ownerId = "p2",
                controllerId = "p2",
                zone = GameZone.LIBRARY
            ),
            CardInstance(
                instanceId = "c_sb",
                oracleId = "o_negate",
                name = "Negate",
                manaCost = "{1}{U}",
                typeLine = "Instant",
                ownerId = "p2",
                controllerId = "p2",
                zone = GameZone.SIDEBOARD
            )
        )

        val summary = com.omnislate.app.data.network.PublicDeckSummary.fromCardPool(
            deckName = "Atraxa Superfriends",
            formatLabel = "Commander",
            cards = samplePool
        )
        assertEquals("Atraxa Superfriends", summary.deckName)
        assertEquals(listOf("Atraxa, Praetors' Voice"), summary.commanderNames)
        assertEquals(listOf("W", "U", "B", "G"), summary.colorIdentity)
        assertEquals(1, summary.commanderCount)
        assertEquals(3, summary.mainboardCount)
        assertEquals(1, summary.sideboardCount)
        assertEquals(1, summary.creatureCount)
        assertEquals(1, summary.spellCount)
        assertEquals(1, summary.artifactEnchantmentCount)
        assertEquals(1, summary.landCount)
        // Non-land CMCs: Atraxa (4) + Swords (1) + Sol Ring (1) = 6 / 3 = 2.0
        assertEquals(2.0f, summary.averageCmc)

        // Verify GuestRoomUpdate and RoomStateSnapshot round-trip over GZIP
        val guestUpdate = com.omnislate.app.data.network.NetworkEnvelope.GuestRoomUpdate(
            senderPlayerId = "opponent_1",
            displayName = "Bob",
            isReady = true,
            deckSummary = summary,
            deckCards = samplePool,
            updateDeck = true,
            rollResult = 18,
            chatMessage = "Ready!"
        )
        val guestB64 = com.omnislate.app.data.network.NetworkEnvelopeCodec.encodeToBase64Gzip(guestUpdate)
        val decodedGuest = com.omnislate.app.data.network.NetworkEnvelopeCodec.decodeFromBase64Gzip(guestB64)
            as com.omnislate.app.data.network.NetworkEnvelope.GuestRoomUpdate
        assertTrue(decodedGuest.isReady)
        assertEquals(18, decodedGuest.rollResult)
        assertEquals("Atraxa Superfriends", decodedGuest.deckSummary?.deckName)

        val roomState = com.omnislate.app.data.network.LobbyRoomState(
            roomId = "room_test",
            phase = com.omnislate.app.data.network.RoomPhase.POST_MATCH,
            startingLife = 25,
            startingHandSize = 6,
            startingPlayerRule = com.omnislate.app.data.network.StartingPlayerRule.LAST_LOSER,
            designatedFirstPlayerId = "opponent_1",
            gamesPlayed = 1,
            winCountsBySeat = mapOf("player_1" to 1),
            lastWinnerSeatId = "player_1",
            lastLoserSeatId = "opponent_1",
            seats = listOf(
                com.omnislate.app.data.network.RoomSeatInfo(
                    seatPlayerId = "opponent_1",
                    displayName = "Bob",
                    isConnected = true,
                    isReady = true,
                    deckSummary = summary
                )
            )
        )
        val roomSnap = com.omnislate.app.data.network.NetworkEnvelope.RoomStateSnapshot(
            roomState = roomState,
            seq = 42L,
            returnToRoomScreen = true
        )
        val roomB64 = com.omnislate.app.data.network.NetworkEnvelopeCodec.encodeToBase64Gzip(roomSnap)
        val decodedRoom = com.omnislate.app.data.network.NetworkEnvelopeCodec.decodeFromBase64Gzip(roomB64)
            as com.omnislate.app.data.network.NetworkEnvelope.RoomStateSnapshot
        assertTrue(decodedRoom.returnToRoomScreen)
        assertEquals(25, decodedRoom.roomState.startingLife)
        assertEquals(1, decodedRoom.roomState.winCountsBySeat["player_1"])

        // Verify StartMatch honors custom startingPlayerId and startingHandSize
        val p1 = PlayerState(playerId = "player_1", name = "Alice", life = 25)
        val p2 = PlayerState(playerId = "opponent_1", name = "Bob", life = 25)
        val p2Deck = (1..10).map { idx ->
            CardInstance(
                instanceId = "p2_$idx",
                oracleId = "o_$idx",
                name = "Card $idx",
                typeLine = "Creature",
                ownerId = "opponent_1",
                controllerId = "opponent_1",
                zone = GameZone.LIBRARY
            )
        }
        val started = GameReducer.reduce(
            MatchState(matchId = "m1", players = listOf(p1, p2), activePlayerId = "player_1", cards = emptyList()),
            GameAction.StartMatch(
                matchId = "m1",
                players = listOf(p1, p2),
                initialCards = p2Deck,
                startingHandSize = 6,
                isMultiplayerMatch = true,
                startingPlayerId = "opponent_1"
            )
        )
        assertEquals("opponent_1", started.activePlayerId)
        assertEquals(6, started.cardsInZone("opponent_1", GameZone.HAND).size)
    }

    @Test
    fun playFormatValidator_validatesCommanderPartnerColorIdentityAndConstructedRules() {
        val tymna = OracleCard(
            oracleId = "o_tymna",
            name = "Tymna the Weaver",
            manaCost = "{1}{W}{B}",
            cmc = 3.0,
            typeLine = "Legendary Creature — Human Cleric",
            oracleText = "Lifelink\nPartner (You can have two commanders if both have partner.)",
            power = "2",
            toughness = "2",
            imageUriNormal = null,
            backImageUri = null,
            allPartsJson = null
        )
        val thrasios = OracleCard(
            oracleId = "o_thrasios",
            name = "Thrasios, Triton Hero",
            manaCost = "{G}{U}",
            cmc = 2.0,
            typeLine = "Legendary Creature — Merfolk Wizard",
            oracleText = "{4}: Scry 1, then reveal the top card of your library.\nPartner",
            power = "1",
            toughness = "3",
            imageUriNormal = null,
            backImageUri = null,
            allPartsJson = null
        )
        val island = OracleCard(
            oracleId = "o_island",
            name = "Island",
            manaCost = "",
            cmc = 0.0,
            typeLine = "Basic Land — Island",
            oracleText = "({T}: Add {U}.)",
            power = null,
            toughness = null,
            imageUriNormal = null,
            backImageUri = null,
            allPartsJson = null
        )
        val bolt = OracleCard(
            oracleId = "o_bolt",
            name = "Lightning Bolt",
            manaCost = "{R}",
            cmc = 1.0,
            typeLine = "Instant",
            oracleText = "Lightning Bolt deals 3 damage to any target.",
            power = null,
            toughness = null,
            imageUriNormal = null,
            backImageUri = null,
            allPartsJson = null
        )
        val swords = OracleCard(
            oracleId = "o_swords",
            name = "Swords to Plowshares",
            manaCost = "{W}",
            cmc = 1.0,
            typeLine = "Instant",
            oracleText = "Exile target creature.",
            power = null,
            toughness = null,
            imageUriNormal = null,
            backImageUri = null,
            allPartsJson = null
        )

        // 1. Valid 100-card Partner deck (Tymna WB + Thrasios GU -> WUBG combined identity)
        val legalPartnerEntries = listOf(
            com.omnislate.app.domain.deck.DeckEditorEntry(
                name = tymna.name,
                quantity = 1,
                zone = com.omnislate.app.domain.deck.DeckZone.COMMANDER,
                card = tymna
            ),
            com.omnislate.app.domain.deck.DeckEditorEntry(
                name = thrasios.name,
                quantity = 1,
                zone = com.omnislate.app.domain.deck.DeckZone.COMMANDER,
                card = thrasios
            ),
            com.omnislate.app.domain.deck.DeckEditorEntry(
                name = swords.name,
                quantity = 1,
                zone = com.omnislate.app.domain.deck.DeckZone.MAIN,
                card = swords
            ),
            com.omnislate.app.domain.deck.DeckEditorEntry(
                name = island.name,
                quantity = 97,
                zone = com.omnislate.app.domain.deck.DeckZone.MAIN,
                card = island
            )
        )
        val legalReport = com.omnislate.app.domain.deck.PlayFormatValidator.validate(
            entries = legalPartnerEntries,
            format = com.omnislate.app.domain.deck.PlayFormat.COMMANDER
        )
        assertTrue("Expected legal Partner Commander deck, got: ${legalReport.issues}", legalReport.isLegal)
        assertEquals(0, legalReport.errorCount)

        // 2. Adding Red Lightning Bolt + duplicate Swords violates color identity & singleton
        val illegalPartnerEntries = listOf(
            com.omnislate.app.domain.deck.DeckEditorEntry(
                name = tymna.name,
                quantity = 1,
                zone = com.omnislate.app.domain.deck.DeckZone.COMMANDER,
                card = tymna
            ),
            com.omnislate.app.domain.deck.DeckEditorEntry(
                name = thrasios.name,
                quantity = 1,
                zone = com.omnislate.app.domain.deck.DeckZone.COMMANDER,
                card = thrasios
            ),
            com.omnislate.app.domain.deck.DeckEditorEntry(
                name = swords.name,
                quantity = 2,
                zone = com.omnislate.app.domain.deck.DeckZone.MAIN,
                card = swords
            ),
            com.omnislate.app.domain.deck.DeckEditorEntry(
                name = bolt.name,
                quantity = 1,
                zone = com.omnislate.app.domain.deck.DeckZone.MAIN,
                card = bolt
            ),
            com.omnislate.app.domain.deck.DeckEditorEntry(
                name = island.name,
                quantity = 95,
                zone = com.omnislate.app.domain.deck.DeckZone.MAIN,
                card = island
            )
        )
        val illegalReport = com.omnislate.app.domain.deck.PlayFormatValidator.validate(
            entries = illegalPartnerEntries,
            format = com.omnislate.app.domain.deck.PlayFormat.COMMANDER
        )
        assertFalse(illegalReport.isLegal)
        assertTrue(illegalReport.issues.any { it.title.contains("Singleton", ignoreCase = true) })
        assertTrue(illegalReport.issues.any { it.title.contains("color identity", ignoreCase = true) })

        // 3. Standard 60-card Constructed validates 4-copy cap & 15-card sideboard cap
        val badStandardEntries = listOf(
            com.omnislate.app.domain.deck.DeckEditorEntry(
                name = bolt.name,
                quantity = 5,
                zone = com.omnislate.app.domain.deck.DeckZone.MAIN,
                card = bolt
            ),
            com.omnislate.app.domain.deck.DeckEditorEntry(
                name = island.name,
                quantity = 55,
                zone = com.omnislate.app.domain.deck.DeckZone.MAIN,
                card = island
            ),
            com.omnislate.app.domain.deck.DeckEditorEntry(
                name = swords.name,
                quantity = 16,
                zone = com.omnislate.app.domain.deck.DeckZone.SIDEBOARD,
                card = swords
            )
        )
        val standardReport = com.omnislate.app.domain.deck.PlayFormatValidator.validate(
            entries = badStandardEntries,
            format = com.omnislate.app.domain.deck.PlayFormat.STANDARD
        )
        assertFalse(standardReport.isLegal)
        assertTrue(standardReport.issues.any { it.title.contains("4-copy", ignoreCase = true) })
        assertTrue(standardReport.issues.any { it.title.contains("Sideboard", ignoreCase = true) })
    }

    @Test
    fun partnerCommanders_trackIndependentCastTaxAndPerCommanderDamage() {
        val alice = PlayerState(playerId = "p1", name = "Alice", life = 40)
        val bob = PlayerState(playerId = "p2", name = "Bob", life = 40)
        val tymna = CardInstance(
            instanceId = "cmd_tymna",
            oracleId = "o_tymna",
            name = "Tymna the Weaver",
            typeLine = "Legendary Creature — Human Cleric",
            power = "2",
            toughness = "2",
            ownerId = "p1",
            controllerId = "p1",
            zone = GameZone.COMMAND,
            isCommander = true
        )
        val thrasios = CardInstance(
            instanceId = "cmd_thrasios",
            oracleId = "o_thrasios",
            name = "Thrasios, Triton Hero",
            typeLine = "Legendary Creature — Merfolk Wizard",
            power = "1",
            toughness = "3",
            ownerId = "p1",
            controllerId = "p1",
            zone = GameZone.COMMAND,
            isCommander = true
        )

        var state = MatchState(
            matchId = "partner_test",
            players = listOf(alice, bob),
            activePlayerId = "p1",
            cards = listOf(tymna, thrasios)
        )

        // Casting Tymna from Command Zone increments Tymna's tax only
        state = GameReducer.reduce(
            state,
            GameAction.MoveCard(instanceId = "cmd_tymna", targetZone = GameZone.STACK)
        )
        val aliceAfterTymna = state.playerById("p1")!!
        assertEquals(1, aliceAfterTymna.castCountForCommander("Tymna the Weaver", isSingleCommander = false))
        assertEquals(0, aliceAfterTymna.castCountForCommander("Thrasios, Triton Hero", isSingleCommander = false))

        // Manual per-commander cast tax adjustment for Thrasios
        state = GameReducer.reduce(
            state,
            GameAction.UpdatePlayerCounters(
                playerId = "p1",
                commanderCastDelta = 2,
                commanderCastKey = "Thrasios, Triton Hero"
            )
        )
        val aliceAfterManual = state.playerById("p1")!!
        assertEquals(1, aliceAfterManual.castCountForCommander("Tymna the Weaver", isSingleCommander = false))
        assertEquals(2, aliceAfterManual.castCountForCommander("Thrasios, Triton Hero", isSingleCommander = false))
        assertEquals(3, aliceAfterManual.commanderCastCount)

        // Per-commander damage dealt to Bob by Tymna vs Thrasios tracked independently
        state = GameReducer.reduce(
            state,
            GameAction.UpdateCommanderDamage(
                playerId = "p2",
                commanderName = "p1::Tymna the Weaver",
                delta = 6
            )
        )
        state = GameReducer.reduce(
            state,
            GameAction.UpdateCommanderDamage(
                playerId = "p2",
                commanderName = "p1::Thrasios, Triton Hero",
                delta = 2
            )
        )
        val bobAfter = state.playerById("p2")!!
        assertEquals(6, bobAfter.commanderDamageReceived["p1::Tymna the Weaver"])
        assertEquals(2, bobAfter.commanderDamageReceived["p1::Thrasios, Triton Hero"])
        assertEquals(32, bobAfter.life)
        assertTrue(state.actionLog.last().message.contains("Thrasios, Triton Hero"))
    }

    @Test
    fun appAndTabletopThemes_roundTripStoredNamesAndResolvePalettes() {
        for (menuTheme in com.omnislate.app.ui.theme.AppThemeId.entries) {
            assertEquals(
                menuTheme,
                com.omnislate.app.ui.theme.AppThemeId.fromStoredName(menuTheme.name)
            )
            // Verify FOLLOW_MENU resolves a valid TabletopPalette for every menu theme
            val followPalette = com.omnislate.app.ui.theme.resolveTabletopPalette(
                tabletopThemeId = com.omnislate.app.ui.theme.TabletopThemeId.FOLLOW_MENU,
                menuThemeId = menuTheme,
                menuColorScheme = com.omnislate.app.ui.theme.ArenaDarkColorScheme
            )
            assertEquals(com.omnislate.app.ui.theme.TabletopThemeId.FOLLOW_MENU, followPalette.themeId)
        }
        for (tabletopTheme in com.omnislate.app.ui.theme.TabletopThemeId.entries) {
            assertEquals(
                tabletopTheme,
                com.omnislate.app.ui.theme.TabletopThemeId.fromStoredName(tabletopTheme.name)
            )
            val palette = com.omnislate.app.ui.theme.resolveTabletopPalette(
                tabletopThemeId = tabletopTheme,
                menuThemeId = com.omnislate.app.ui.theme.AppThemeId.ARENA_GOLD,
                menuColorScheme = com.omnislate.app.ui.theme.ArenaDarkColorScheme
            )
            assertEquals(tabletopTheme, palette.themeId)
        }
        assertEquals(
            com.omnislate.app.ui.theme.AppThemeId.ARENA_GOLD,
            com.omnislate.app.ui.theme.AppThemeId.fromStoredName("unknown_theme")
        )
        assertEquals(
            com.omnislate.app.ui.theme.TabletopThemeId.COMMANDER_ART,
            com.omnislate.app.ui.theme.TabletopThemeId.fromStoredName("unknown_playmat")
        )

        // Custom dark vs light menu color derivation auto-detects dark/light contrast
        val customDark = com.omnislate.app.ui.theme.CustomThemePaletteConfig(
            menuPrimaryHex = 0xFFC084FCL,
            menuSecondaryHex = 0xFF38BDF8L,
            menuBackgroundHex = 0xFF0E101AL
        )
        val (_, isDarkCustom) = com.omnislate.app.ui.theme.buildCustomMenuColorScheme(customDark)
        assertTrue(isDarkCustom)

        val customLight = com.omnislate.app.ui.theme.CustomThemePaletteConfig(
            menuPrimaryHex = 0xFFB45309L,
            menuSecondaryHex = 0xFF0284C7L,
            menuBackgroundHex = 0xFFF5F1E8L
        )
        val (_, isLightAsDark) = com.omnislate.app.ui.theme.buildCustomMenuColorScheme(customLight)
        assertFalse(isLightAsDark)

        // Custom tabletop palette builds cleanly with CUSTOM_COLOR id
        val customPlaymat = com.omnislate.app.ui.theme.buildCustomTabletopPalette(customDark)
        assertEquals(com.omnislate.app.ui.theme.TabletopThemeId.CUSTOM_COLOR, customPlaymat.themeId)

        // Commander Art backdrop with custom HUD/accent colors preserves COMMANDER_ART and disables procedural pattern
        val commanderWithCustomColors = customDark.copy(
            tabletopBgHex = 0xFF14182CL,
            tabletopAccentHex = 0xFFFF8C42L,
            tabletopSecondaryHex = 0xFF22D3EEL,
            useCustomColorsOnImagePlaymat = true
        )
        val cmdrPalette = com.omnislate.app.ui.theme.resolveTabletopPalette(
            tabletopThemeId = com.omnislate.app.ui.theme.TabletopThemeId.COMMANDER_ART,
            menuThemeId = com.omnislate.app.ui.theme.AppThemeId.ARENA_GOLD,
            menuColorScheme = com.omnislate.app.ui.theme.ArenaDarkColorScheme,
            customColors = commanderWithCustomColors
        )
        assertEquals(com.omnislate.app.ui.theme.TabletopThemeId.COMMANDER_ART, cmdrPalette.themeId)
        assertEquals(com.omnislate.app.ui.theme.PlaymatPattern.NONE, cmdrPalette.pattern)
        assertEquals(
            androidx.compose.ui.graphics.Color(0xFFFF8C42L),
            cmdrPalette.accentPrimary
        )

        // Scryfall art_crop derivation converts /normal/ card URIs cleanly
        assertEquals(
            "https://cards.scryfall.io/art_crop/front/a/b/abc.jpg",
            com.omnislate.app.ui.theme.deriveScryfallArtCropUri(
                "https://cards.scryfall.io/normal/front/a/b/abc.jpg"
            )
        )
    }

    @Test
    fun enhancedThemeSystems_presetsAutoPalettePatternOverrideSleevesAndDeckProfiles() {
        // 1. All 10 Ravnica Guilds + 10 Shards/Wedges exist with unique IDs
        assertEquals(10, com.omnislate.app.ui.theme.MtgGuildPresets.size)
        assertEquals(10, com.omnislate.app.ui.theme.MtgShardWedgePresets.size)
        val allPresets = com.omnislate.app.ui.theme.MtgGuildPresets + com.omnislate.app.ui.theme.MtgShardWedgePresets
        assertEquals(20, allPresets.map { it.id }.toSet().size)

        // 2. Auto-Palette pixel extractor derives a vibrant primary, distinct secondary, and dark HUD tint
        val pixels = IntArray(400) { idx ->
            when {
                idx < 180 -> 0xFFE63946.toInt() // Vibrant crimson
                idx < 300 -> 0xFF00B4D8.toInt() // Vibrant cyan
                else -> 0xFF1A1423.toInt()      // Dark shadow
            }
        }
        val extracted = com.omnislate.app.ui.theme.extractPaletteFromPixels(pixels)
        assertTrue(extracted.primaryHex != extracted.secondaryHex)
        val (_, isExtractedDark) = com.omnislate.app.ui.theme.buildCustomMenuColorScheme(
            com.omnislate.app.ui.theme.CustomThemePaletteConfig(
                menuPrimaryHex = extracted.primaryHex,
                menuSecondaryHex = extracted.secondaryHex,
                menuBackgroundHex = extracted.backgroundHex
            )
        )
        assertTrue(isExtractedDark)

        // 3. Independent PlaymatPattern override (21 fine & classic patterns) & intensity slider propagation
        assertEquals(21, com.omnislate.app.ui.theme.PlaymatPattern.entries.size)
        for (pattern in com.omnislate.app.ui.theme.PlaymatPattern.entries) {
            assertEquals(
                pattern,
                com.omnislate.app.ui.theme.PlaymatPattern.fromNullableStoredName(pattern.name)
            )
        }
        val patternOverrideConfig = com.omnislate.app.ui.theme.CustomThemePaletteConfig(
            playmatPatternOverride = com.omnislate.app.ui.theme.PlaymatPattern.RUNIC_CIRCLE.name,
            playmatPatternIntensity = 1.65f
        )
        val velvetWithRunes = com.omnislate.app.ui.theme.resolveTabletopPalette(
            tabletopThemeId = com.omnislate.app.ui.theme.TabletopThemeId.VELVET_FELT,
            menuThemeId = com.omnislate.app.ui.theme.AppThemeId.ARENA_GOLD,
            menuColorScheme = com.omnislate.app.ui.theme.ArenaDarkColorScheme,
            customColors = patternOverrideConfig
        )
        assertEquals(com.omnislate.app.ui.theme.PlaymatPattern.RUNIC_CIRCLE, velvetWithRunes.pattern)
        assertEquals(1.65f, velvetWithRunes.patternIntensity, 0.001f)
        assertNull(com.omnislate.app.ui.theme.PlaymatPattern.fromNullableStoredName(null))
        assertEquals(
            com.omnislate.app.ui.theme.PlaymatPattern.PEBBLED_LEATHER,
            com.omnislate.app.ui.theme.PlaymatPattern.fromNullableStoredName("PEBBLED_LEATHER")
        )
        assertEquals(
            com.omnislate.app.ui.theme.PlaymatPattern.CRT_SCANLINES,
            com.omnislate.app.ui.theme.PlaymatPattern.fromNullableStoredName("CRT_SCANLINES")
        )

        // 4. Card sleeves (Classic MTG Back, 10 Ravnica Guilds, & 10 Solid Textured sleeves) round-trip cleanly
        assertTrue(com.omnislate.app.ui.theme.CardSleeveId.entries.size >= 30)
        assertTrue(
            com.omnislate.app.ui.theme.CardSleeveId.CLASSIC_MTG_BACK in
                com.omnislate.app.ui.theme.CardSleeveId.entries
        )
        assertEquals(
            10,
            com.omnislate.app.ui.theme.CardSleeveId.entries.count {
                it.category == com.omnislate.app.ui.theme.SleeveCategory.GUILD_CRESTS
            }
        )
        assertTrue(
            com.omnislate.app.ui.theme.CardSleeveId.entries.count {
                it.category == com.omnislate.app.ui.theme.SleeveCategory.SOLID_TEXTURED
            } >= 10
        )
        for (sleeve in com.omnislate.app.ui.theme.CardSleeveId.entries) {
            assertEquals(sleeve, com.omnislate.app.ui.theme.CardSleeveId.fromStoredName(sleeve.name))
        }
        assertEquals(
            com.omnislate.app.ui.theme.CardSleeveId.CLASSIC_ARCANE,
            com.omnislate.app.ui.theme.CardSleeveId.fromStoredName("unknown_sleeve")
        )

        // 5. SavedCustomThemeSlot JSON round-trip
        val izzetPreset = com.omnislate.app.ui.theme.MtgGuildPresets.first { it.id == "izzet" }
        val customSlot = com.omnislate.app.ui.theme.SavedCustomThemeSlot(
            id = "slot_izzet",
            name = "Izzet Storm",
            config = com.omnislate.app.ui.theme.CustomThemePaletteConfig(
                tabletopAccentHex = izzetPreset.primaryHex,
                tabletopSecondaryHex = izzetPreset.secondaryHex,
                tabletopBgHex = izzetPreset.backgroundHex,
                playmatPatternOverride = com.omnislate.app.ui.theme.PlaymatPattern.SUBTLE_GRID.name
            )
        )
        val encodedSlots = com.omnislate.app.data.persistence.MatchPersistenceRepository.defaultJson.encodeToString(
            kotlinx.serialization.builtins.ListSerializer(com.omnislate.app.ui.theme.SavedCustomThemeSlot.serializer()),
            listOf(customSlot)
        )
        val decodedSlots = com.omnislate.app.data.persistence.MatchPersistenceRepository.defaultJson.decodeFromString(
            kotlinx.serialization.builtins.ListSerializer(com.omnislate.app.ui.theme.SavedCustomThemeSlot.serializer()),
            encodedSlots
        )
        assertEquals(1, decodedSlots.size)
        assertEquals("Izzet Storm", decodedSlots.first().name)
        assertEquals(izzetPreset.primaryHex, decodedSlots.first().config.tabletopAccentHex)

        // 6. Per-deck theme profile resolves overrides cleanly and falls back to global when unset
        val globalSettings = com.omnislate.app.ui.AppSettings(
            appThemeId = com.omnislate.app.ui.theme.AppThemeId.ARENA_GOLD.name,
            tabletopThemeId = com.omnislate.app.ui.theme.TabletopThemeId.VELVET_FELT.name,
            cardSleeveId = com.omnislate.app.ui.theme.CardSleeveId.CLASSIC_ARCANE.name,
            savedCustomThemes = listOf(customSlot)
        )
        val plainDeck = com.omnislate.app.data.persistence.SavedDeck(
            deckId = "d_plain",
            name = "Plain Deck",
            rawContent = "1 Island"
        )
        assertFalse(plainDeck.hasCustomThemeProfile)
        val fallbackTheme = com.omnislate.app.ui.resolveEffectiveThemeState(globalSettings, plainDeck)
        assertEquals(com.omnislate.app.ui.theme.TabletopThemeId.VELVET_FELT, fallbackTheme.tabletopThemeId)
        assertEquals(com.omnislate.app.ui.theme.CardSleeveId.CLASSIC_ARCANE, fallbackTheme.cardSleeveId)
        assertNull(fallbackTheme.activeDeckProfileName)

        val themedDeck = plainDeck.copy(
            deckId = "d_izzet",
            name = "Niv-Mizzet Storm",
            preferredTabletopThemeId = com.omnislate.app.ui.theme.TabletopThemeId.CUSTOM_COLOR.name,
            preferredPlaymatPattern = com.omnislate.app.ui.theme.PlaymatPattern.NYX_STARS.name,
            preferredCardSleeveId = com.omnislate.app.ui.theme.CardSleeveId.AMETHYST_NYX.name,
            preferredCustomThemeSlotId = "slot_izzet"
        )
        assertTrue(themedDeck.hasCustomThemeProfile)
        val deckEffective = com.omnislate.app.ui.resolveEffectiveThemeState(globalSettings, themedDeck)
        assertEquals("Niv-Mizzet Storm", deckEffective.activeDeckProfileName)
        assertEquals(com.omnislate.app.ui.theme.TabletopThemeId.CUSTOM_COLOR, deckEffective.tabletopThemeId)
        assertEquals(com.omnislate.app.ui.theme.CardSleeveId.AMETHYST_NYX, deckEffective.cardSleeveId)
        assertEquals(izzetPreset.primaryHex, deckEffective.customColors.tabletopAccentHex)
        assertEquals(
            com.omnislate.app.ui.theme.PlaymatPattern.NYX_STARS.name,
            deckEffective.customColors.playmatPatternOverride
        )
    }

    private class FakeCardDao(initialCards: List<OracleCard>) : CardDao {
        private val cards = initialCards.toMutableList()
        private val countFlow = MutableStateFlow(cards.size)

        override suspend fun upsertCards(cards: List<OracleCard>) {
            this.cards.addAll(cards)
            countFlow.value = this.cards.size
        }

        override suspend fun rebuildFts() = Unit

        override fun observeCardCount(): Flow<Int> = countFlow

        override suspend fun getCardCount(): Int = cards.size

        override suspend fun searchCardsFts(
            ftsQuery: String,
            rawQuery: String,
            limit: Int
        ): List<OracleCard> = searchCardsByNameOrType(rawQuery, limit)

        override suspend fun searchCardsByNameOrType(query: String, limit: Int): List<OracleCard> {
            return cards.filter {
                it.name.contains(query, ignoreCase = true) ||
                    it.typeLine.contains(query, ignoreCase = true)
            }.take(limit)
        }

        override suspend fun findCardByName(name: String): OracleCard? {
            return cards.firstOrNull {
                it.name.equals(name, ignoreCase = true) ||
                    it.name.startsWith("$name // ", ignoreCase = true)
            }
        }

        override suspend fun searchTokens(query: String, limit: Int): List<OracleCard> {
            return cards.filter { card ->
                val isToken = card.typeLine.contains("Token", ignoreCase = true) ||
                    card.typeLine.contains("Emblem", ignoreCase = true)
                val matches = query.isBlank() ||
                    card.name.contains(query, ignoreCase = true) ||
                    card.typeLine.contains(query, ignoreCase = true) ||
                    (card.oracleText?.contains(query, ignoreCase = true) == true)
                isToken && matches
            }.take(limit)
        }

        override suspend fun getCardByOracleId(oracleId: String): OracleCard? {
            return cards.firstOrNull { it.oracleId == oracleId }
        }

        override suspend fun searchCardsFiltered(
            query: androidx.sqlite.db.SupportSQLiteQuery
        ): List<OracleCard> = cards

        override suspend fun countCardsFiltered(
            query: androidx.sqlite.db.SupportSQLiteQuery
        ): Int = cards.size
    }
}
