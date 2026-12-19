package com.omnislate.app

import com.omnislate.app.data.local.ArenaDatabase
import com.omnislate.app.data.remote.MtgjsonPreconRepository
import com.omnislate.app.data.remote.OracleCardImporter
import com.omnislate.app.data.remote.PreconDeckSummary
import com.omnislate.app.data.remote.ScryfallOracleSyncer
import com.omnislate.app.domain.deck.DeckEditorEntry
import com.omnislate.app.domain.deck.DeckParser
import com.omnislate.app.domain.deck.DeckSerializer
import com.omnislate.app.domain.deck.DeckZone
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.MatchState
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.game.model.TargetingArrow
import com.omnislate.app.game.model.TurnPhase
import com.omnislate.app.ui.session.toCardInstance
import java.io.File
import kotlin.random.Random
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Capture-only fixtures. Parse public decks and allocate cards from each player's actual library. */
internal class StoreMatches(private val directory: File, private val database: ArenaDatabase) {
    private val parser = DeckParser(database.cardDao())

    suspend fun importCatalog() {
        val importer = OracleCardImporter(database, ScryfallOracleSyncer.defaultJson)
        val result = directory.resolve("oracle.jsonl.gz").inputStream().use { importer.importArchive(it) {} }
        check(result.stored > 30_000) { "Expected a complete Oracle catalog, found ${result.stored} cards" }
    }

    suspend fun commanderDeck(file: String): List<DeckEditorEntry> {
        val raw = directory.resolve("$file.json").readText()
        val deck = MtgjsonPreconRepository.parseMtgjsonDeckJson(
            raw,
            PreconDeckSummary("C17", "${file}_C17", file, type = "commander")
        )
        val parsed = parser.parse(deck.rawPlaintext)
        check(parsed.commanderCount == 1 && parsed.mainboardCount == 99 && parsed.unrecognizedCards.isEmpty()) {
            "Could not resolve $file. Main ${parsed.mainboardCount}, commander ${parsed.commanderCount}, missing ${parsed.unrecognizedNames}"
        }
        // The Oracle catalog may point at a newer crossover edition. Use the set and
        // printing identifiers from the original decklist, only in the screenshot fixture.
        val data = Json.parseToJsonElement(raw).jsonObject.getValue("data").jsonObject
        val printings = buildMap {
            for (zone in listOf("commander", "mainBoard")) {
                for (element in data.getValue(zone).jsonArray) {
                    val card = element.jsonObject
                    check(card.getValue("setCode").jsonPrimitive.content == "C17")
                    val name = card.getValue("name").jsonPrimitive.content
                    val id = card.getValue("identifiers").jsonObject.getValue("scryfallId").jsonPrimitive.content
                    put(name, id)
                }
            }
        }
        return DeckSerializer.fromParseResult(parsed).map { it.withPrinting(printings.getValue(it.name)) }
    }

    private fun DeckEditorEntry.withPrinting(id: String): DeckEditorEntry {
        val uuid = java.util.UUID.fromString(id)
        val url = "https://cards.scryfall.io/normal/front/${id[0]}/${id[1]}/$uuid.jpg"
        return copy(card = requireNotNull(card).copy(imageUriNormal = url))
    }

    // Every visible combat card is pinned, including basic lands. Hidden cards need no art.
    private val combatPrintings = mapOf(
        "Baneslayer Angel" to "4bd3014b-94bb-4a9f-92cf-239a2dcc7e97", // M21
        "Stomping Ground" to "dcaa1ff6-304e-4660-9df3-36de8e89592e", // RNA
        "Scavenging Ooze" to "8c504c23-1e9a-411b-9cfe-4180d0c744f6", // FDN
        "Bloodbraid Elf" to "bb6a56ec-4b16-46d4-a1fc-4688e7a89574", // J25
        "Lightning Bolt" to "e768c957-3a1f-42f5-853a-96942f645df5", // M11
        "Serra Angel" to "b8c5e74c-96e7-4a1f-93b7-14d776fe4b2d", // FDN
        "Embercleave" to "aaae15dd-11b6-4421-99e9-365c7fe4a5d6", // ELD
        "Giant Growth" to "340c33e0-2e41-4e08-a958-124860225735", // M11
        "Llanowar Elves" to "c4d1835a-913f-4979-953b-ddd933214538", // M11
        "Rootbound Crag" to "b6f59e19-9ac1-4f86-893e-5b3364122fc6", // XLN
        "Ajani's Pridemate" to "222c1a68-e34c-4103-b1be-17d4ceaef6ce", // FDN
        "Questing Beast" to "e41cf82d-3213-47ce-a015-6e51a8b07e4f", // ELD
        "Birds of Paradise" to "307d4236-1e54-43e3-83f1-063d49d16dda", // M12
        "Soul Warden" to "d96266b3-a7cb-40ce-a328-ac13719fe5f0", // MM3
        "Castle Ardenvale" to "65e4de2e-47d2-4967-be31-9df0057a9c74", // TDC
        "Mountain" to "15a7deb5-0163-42a5-90c7-388f8dda83fb", // C17
        "Forest" to "439d196c-551e-4e38-8dbf-65b328d50df6", // C17
        "Plains" to "1927feea-a2ee-43ca-a413-9084be8f50a2" // C17
    )

    private suspend fun duelDeck(spells: List<String>, lands: String): List<DeckEditorEntry> {
        val parsed = parser.parse(spells.joinToString("\n") { "4 $it" } + "\n" + lands)
        check(parsed.mainboardCount == 60 && parsed.unrecognizedCards.isEmpty()) { parsed.unrecognizedNames }
        return DeckSerializer.fromParseResult(parsed).map { entry ->
            combatPrintings[entry.name]?.let { entry.withPrinting(it) } ?: entry
        }
    }

    private class Seat(index: Int, name: String, life: Int, deck: List<DeckEditorEntry>) {
        val player = PlayerState("p$index", name, life = life, seatColorIndex = index - 1)
        private val library = deck.flatMap { entry ->
            List(entry.quantity) { copy ->
                requireNotNull(entry.card).toCardInstance(
                    player.playerId, GameZone.LIBRARY, isCommander = entry.zone == DeckZone.COMMANDER,
                    instanceId = "$index-${entry.name}-$copy"
                )
            }
        }.shuffled(Random(index)).toMutableList()
        private val placed = mutableListOf<CardInstance>()

        fun play(name: String, tapped: Boolean = false, boost: Int = 0): String {
            val card = take(name).copy(
                zone = GameZone.BATTLEFIELD, isTapped = tapped,
                counters = if (boost == 0) emptyMap() else mapOf("+1/+1" to boost)
            )
            placed += card
            return card.instanceId
        }

        private fun take(name: String): CardInstance {
            val index = library.indexOfFirst { it.name == name }
            check(index >= 0) { "${player.name} has no remaining copy of $name" }
            return library.removeAt(index)
        }

        fun hand(vararg names: String) {
            names.forEach { placed += take(it).copy(zone = GameZone.HAND) }
        }

        fun finish(handSize: Int, graveyard: Int): List<CardInstance> {
            repeat(handSize - placed.count { it.zone == GameZone.HAND }) {
                placed += library.removeAt(0).copy(zone = GameZone.HAND)
            }
            repeat(graveyard) { placed += library.removeAt(0).copy(zone = GameZone.GRAVEYARD) }
            return placed + library
        }
    }

    suspend fun pod(): MatchState {
        val dragons = Seat(1, "Kai", 33, commanderDeck("DraconicDomination")).apply {
            play("The Ur-Dragon")
            play("Scourge of Valkas")
            play("Dragonspeaker Shaman")
            play("Sunscorch Regent", boost = 3)
            play("Sol Ring")
            play("Dragon Tempest")
            play("Command Tower")
            play("Path of Ancestry")
            repeat(3) { play("Mountain", tapped = true) }
            repeat(2) { play("Forest") }
            play("Island")
            play("Swamp")
            play("Plains")
            hand("Atarka, World Render", "Lightning Greaves", "Cultivate", "Crux of Fate",
                "Kindred Discovery", "Haven of the Spirit Dragon", "Steel Hellkite")
        }
        val vampires = Seat(2, "Mira", 27, commanderDeck("VampiricBloodlust")).apply {
            play("Edgar Markov")
            play("Vampire Nighthawk", boost = 2)
            play("Blood Artist", boost = 1)
            repeat(3) { play("Swamp", tapped = true) }
            repeat(2) { play("Plains") }
            play("Command Tower")
            play("Sol Ring")
        }
        val cats = Seat(3, "Sol", 39, commanderDeck("FelineFerocity")).apply {
            play("Arahbo, Roar of the World")
            play("Mirri, Weatherlight Duelist")
            play("Fleecemane Lion", boost = 1)
            repeat(4) { play("Forest") }
            repeat(3) { play("Plains", tapped = true) }
            play("Command Tower")
            play("Lightning Greaves")
        }
        val wizards = Seat(4, "Rowan", 24, commanderDeck("ArcaneWizardry")).apply {
            play("Inalla, Archmage Ritualist")
            play("Kess, Dissident Mage")
            play("Niv-Mizzet, the Firemind")
            repeat(3) { play("Island") }
            repeat(2) { play("Mountain", tapped = true) }
            repeat(2) { play("Swamp") }
            play("Fellwar Stone")
        }
        val seats = listOf(dragons, vampires, cats, wizards)
        val cards = seats.flatMapIndexed { i, seat -> seat.finish(listOf(7, 4, 5, 6)[i], listOf(5, 8, 4, 11)[i]) }
        check(cards.size == 400 && cards.count { it.isCommander && it.zone == GameZone.BATTLEFIELD } == 4)
        return MatchState("commander", seats.map { it.player }, "p1", currentPhase = TurnPhase.MAIN_1,
            turnNumber = 10, cards = cards, isMultiplayerMatch = true, elapsedMatchSeconds = 2476)
    }

    suspend fun combat(): MatchState {
        val attackers = Seat(1, "Kai", 13, duelDeck(listOf(
            "Llanowar Elves", "Scavenging Ooze", "Questing Beast", "Lightning Bolt", "Birds of Paradise",
            "Giant Growth", "Bloodbraid Elf", "Rancor", "Embercleave"
        ), "10 Forest\n6 Mountain\n4 Stomping Ground\n4 Rootbound Crag"))
        val defenders = Seat(2, "Mira", 17, duelDeck(listOf(
            "Soul Warden", "Ajani's Pridemate", "Baneslayer Angel", "Serra Angel", "Swords to Plowshares",
            "Path to Exile", "Heliod, Sun-Crowned", "Restoration Angel", "Sun Titan"
        ), "20 Plains\n4 Castle Ardenvale"))
        attackers.play("Llanowar Elves")
        val beast = attackers.play("Questing Beast")
        val ooze = attackers.play("Scavenging Ooze", tapped = true, boost = 3)
        attackers.play("Birds of Paradise")
        attackers.play("Stomping Ground")
        attackers.play("Rootbound Crag", tapped = true)
        repeat(3) { attackers.play("Forest") }
        repeat(2) { attackers.play("Mountain", tapped = true) }
        attackers.hand("Lightning Bolt", "Giant Growth", "Embercleave", "Bloodbraid Elf", "Forest")
        val angel = defenders.play("Baneslayer Angel")
        defenders.play("Soul Warden")
        val cat = defenders.play("Ajani's Pridemate", boost = 4)
        defenders.play("Serra Angel")
        repeat(4) { defenders.play("Plains") }
        repeat(2) { defenders.play("Plains", tapped = true) }
        defenders.play("Castle Ardenvale")
        val cards = attackers.finish(5, 4) + defenders.finish(4, 5)
        cards.filter { it.zone == GameZone.BATTLEFIELD || (it.zone == GameZone.HAND && it.ownerId == "p1") }
            .forEach { check(it.name in combatPrintings) { "Select a printing for ${it.name}" } }
        return MatchState("combat", listOf(attackers.player, defenders.player), "p1",
            currentPhase = TurnPhase.BLOCKERS, turnNumber = 8, isMultiplayerMatch = true,
            cards = cards, elapsedMatchSeconds = 853,
            arrows = listOf(TargetingArrow("block-1", angel, beast, 0xFF38BDF8),
                TargetingArrow("block-2", cat, ooze, 0xFF38BDF8)))
    }
}
