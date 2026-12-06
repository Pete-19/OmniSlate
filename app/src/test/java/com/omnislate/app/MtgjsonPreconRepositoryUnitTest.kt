package com.omnislate.app

import com.omnislate.app.data.remote.MtgjsonPreconRepository
import com.omnislate.app.data.remote.PreconCategory
import com.omnislate.app.data.remote.PreconDeckSummary
import com.omnislate.app.domain.deck.PlayFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MtgjsonPreconRepositoryUnitTest {

    @Test
    fun parseDeckListJson_filtersNonPlayableAndSortsNewestFirst() {
        val raw = """
            {
              "meta": { "date": "2026-12-05", "version": "5.3.0+20261205" },
              "data": [
                { "code": "SLD", "fileName": "SomeDrop_SLD", "name": "Some Drop", "releaseDate": "2026-12-01", "type": "Secret Lair Drop" },
                { "code": "BLB", "fileName": "BundleLands_BLB", "name": "Bundle Lands", "releaseDate": "2024-08-02", "type": "Bundle Land Pack" },
                { "code": "Q08", "fileName": "IzzetPhoenix_Q08", "name": "Izzet Phoenix", "releaseDate": "2022-11-04", "type": "Pioneer Challenger Deck" },
                { "code": "TRC", "fileName": "FederationFleet_TRC", "name": "Federation Fleet", "releaseDate": "2026-11-13", "type": "Commander Deck" },
                { "code": "FDN", "fileName": "StarterCat_FDN", "name": "Cats", "releaseDate": "2024-11-15", "type": "Starter Kit" }
              ]
            }
        """.trimIndent()

        val (decks, metaDate) = MtgjsonPreconRepository.parseDeckListJson(raw)

        assertEquals("2026-12-05", metaDate)
        assertEquals(listOf("FederationFleet_TRC", "StarterCat_FDN", "IzzetPhoenix_Q08"), decks.map { it.fileName })
        assertEquals(PreconCategory.COMMANDER, decks[0].category)
        assertEquals(PlayFormat.COMMANDER, decks[0].suggestedPlayFormat)
        assertEquals(PreconCategory.STARTER, decks[1].category)
        assertEquals(PlayFormat.STANDARD, decks[1].suggestedPlayFormat)
        assertEquals(PreconCategory.CHALLENGER, decks[2].category)
        assertEquals(PlayFormat.PIONEER, decks[2].suggestedPlayFormat)
    }

    @Test
    fun filterCollectorEditionDuplicates_hidesTwinsOnly() {
        val decks = listOf(
            PreconDeckSummary("TRC", "FederationFleet_TRC", "Federation Fleet", "2026-11-13", "Commander Deck"),
            PreconDeckSummary("TRC", "FederationFleetCE_TRC", "Federation Fleet Collector's Edition", "2026-11-13", "Commander Deck"),
            PreconDeckSummary("FIC", "CounterBlitz_FIC", "Counter Blitz (FINAL FANTASY X)", "2025-06-13", "Commander Deck"),
            PreconDeckSummary("FIC", "CounterBlitzCE_FIC", "Counter Blitz Collector's Edition (FINAL FANTASY X)", "2025-06-13", "Commander Deck"),
            PreconDeckSummary("XYZ", "SoloCE_XYZ", "Unique Collector's Edition", "2025-01-01", "Commander Deck")
        )

        val filtered = MtgjsonPreconRepository.filterCollectorEditionDuplicates(decks)

        assertEquals(
            listOf("FederationFleet_TRC", "CounterBlitz_FIC", "SoloCE_XYZ"),
            filtered.map { it.fileName }
        )
    }

    @Test
    fun parseMtgjsonDeckJson_deduplicatesDfcFacesAndMergesFoilSplits() {
        val raw = """
            {
              "meta": { "date": "2026-12-05" },
              "data": {
                "code": "TRC",
                "name": "Federation Fleet",
                "releaseDate": "2026-11-13",
                "type": "Commander Deck",
                "commander": [
                  { "name": "Jean-Luc Picard, Luminary", "count": 1, "setCode": "TRC", "number": "3", "colorIdentity": ["R", "U", "W"] }
                ],
                "mainBoard": [
                  { "name": "Delver of Secrets // Insectile Aberration", "count": 1, "setCode": "ISD", "number": "51", "side": "a" },
                  { "name": "Delver of Secrets // Insectile Aberration", "count": 1, "setCode": "ISD", "number": "51", "side": "b" },
                  { "name": "Wear // Tear", "count": 1, "setCode": "DGM", "number": "135a", "side": "a" },
                  { "name": "Wear // Tear", "count": 1, "setCode": "DGM", "number": "135b", "side": "b" },
                  { "name": "Island", "count": 5, "setCode": "TRC", "number": "260", "isFoil": false },
                  { "name": "Island", "count": 2, "setCode": "TRC", "number": "260", "isFoil": true }
                ],
                "sideBoard": [
                  { "name": "Sol Ring", "count": 1, "setCode": "TRC", "number": "100" }
                ]
              }
            }
        """.trimIndent()

        val summary = PreconDeckSummary("TRC", "FederationFleet_TRC", "Federation Fleet", "2026-11-13", "Commander Deck")
        val loaded = MtgjsonPreconRepository.parseMtgjsonDeckJson(raw, summary)

        assertEquals(1, loaded.commanderCount)
        assertEquals(9, loaded.mainboardCount) // 1 Delver + 1 Wear//Tear + 7 Islands
        assertEquals(1, loaded.sideboardCount)
        assertEquals(listOf("W", "U", "R"), loaded.colorIdentity)
        assertEquals(listOf("Jean-Luc Picard, Luminary"), loaded.commanderNames)
        assertTrue(loaded.rawPlaintext.contains("// NAME: Federation Fleet"))
        assertTrue(loaded.rawPlaintext.contains("Commander\n1 Jean-Luc Picard, Luminary (TRC) 3"))
        assertTrue(loaded.rawPlaintext.contains("7 Island (TRC) 260"))
        assertTrue(loaded.rawPlaintext.contains("1 Delver of Secrets // Insectile Aberration (ISD) 51"))
        assertTrue(loaded.rawPlaintext.contains("1 Wear // Tear (DGM) 135a"))
        assertTrue(loaded.rawPlaintext.contains("Sideboard\n1 Sol Ring (TRC) 100"))
    }

    @Test
    fun parseMtgjsonDeckJson_displayCommanderFallbackPrevents101CardDuplicate() {
        val raw = """
            {
              "data": {
                "code": "C16",
                "name": "Legacy Test",
                "type": "Commander Deck",
                "commander": [],
                "displayCommander": [
                  { "name": "Atraxa, Praetors' Voice", "count": 1, "setCode": "C16", "number": "28", "colorIdentity": ["G", "W", "B", "U"] }
                ],
                "mainBoard": [
                  { "name": "Atraxa, Praetors' Voice", "count": 1, "setCode": "C16", "number": "28" },
                  { "name": "Forest", "count": 99, "setCode": "C16", "number": "350" }
                ],
                "sideBoard": []
              }
            }
        """.trimIndent()

        val summary = PreconDeckSummary("C16", "LegacyTest_C16", "Legacy Test", "2016-11-11", "Commander Deck")
        val loaded = MtgjsonPreconRepository.parseMtgjsonDeckJson(raw, summary)

        assertEquals(1, loaded.commanderCount)
        assertEquals(99, loaded.mainboardCount)
        assertEquals(100, loaded.totalCardCount)
        assertEquals(listOf("W", "U", "B", "G"), loaded.colorIdentity)
    }

    @Test
    fun parseMtgjsonDeckJson_computesCompositionAverageMvAndRarities() {
        val raw = """
            {
              "data": {
                "code": "BLC",
                "name": "Stats Sample",
                "releaseDate": "2024-08-02",
                "type": "Commander Deck",
                "commander": [
                  { "name": "Test Leader", "count": 1, "types": ["Creature"], "manaValue": 4.0, "rarity": "mythic", "colorIdentity": ["R", "G"] }
                ],
                "mainBoard": [
                  { "name": "Elf Friend", "count": 2, "types": ["Creature"], "manaValue": 2.0, "rarity": "common" },
                  { "name": "Bolt Spell", "count": 1, "types": ["Instant"], "manaValue": 1.0, "rarity": "uncommon" },
                  { "name": "Signet Rock", "count": 1, "types": ["Artifact"], "manaValue": 2.0, "rarity": "uncommon" },
                  { "name": "Fancy Land", "count": 1, "types": ["Land"], "manaValue": 0.0, "rarity": "rare" },
                  { "name": "Forest", "count": 4, "types": ["Land"], "manaValue": 0.0, "rarity": "common" }
                ],
                "sideBoard": []
              }
            }
        """.trimIndent()

        val summary = PreconDeckSummary("BLC", "StatsSample_BLC", "Stats Sample", "2024-08-02", "Commander Deck")
        val loaded = MtgjsonPreconRepository.parseMtgjsonDeckJson(raw, summary)

        assertEquals(3, loaded.creatureCount)
        assertEquals(1, loaded.spellCount)
        assertEquals(1, loaded.artifactEnchantmentCount)
        assertEquals(5, loaded.landCount)
        assertEquals(6, loaded.uniqueCardCount)
        // Non-lands: 4 + 2 + 2 + 1 + 2 = 11 across 5 cards = 2.2
        assertEquals(2.2f, loaded.averageManaValue, 0.001f)
        assertEquals(1, loaded.mythicCount)
        assertEquals(1, loaded.rareCount)
        assertEquals(2, loaded.uncommonCount)
        assertEquals(6, loaded.commonCount)
        assertEquals("Aug 2, 2024", summary.formattedReleaseDate)
        assertEquals("~100 cards", summary.typicalSizeLabel)
        assertEquals("Singleton", summary.structureLabel)
    }

    @Test
    fun parseSetNamesJson_extractsOnlyFactualCodeToNameMap() {
        val raw = """
            {
              "object": "list",
              "data": [
                { "code": "blc", "name": "Bloomburrow Commander", "icon_svg_uri": "https://svgs.scryfall.io/sets/blc.svg" },
                { "code": "fdn", "name": "Foundations" },
                { "code": "", "name": "Ignored" }
              ]
            }
        """.trimIndent()

        val map = MtgjsonPreconRepository.parseSetNamesJson(raw)

        assertEquals(
            mapOf("BLC" to "Bloomburrow Commander", "FDN" to "Foundations"),
            map
        )
    }

    @Test
    fun parseMtgjsonDeckJson_buildsCommanderAndSpotlightArtCropUri() {
        val cmdrId = "901eaed9-dbea-4a31-87b0-e17e9bcabfed"
        val cmdrDeckRaw = """
            {
              "data": {
                "code": "TRC",
                "name": "Federation Fleet",
                "type": "Commander Deck",
                "commander": [
                  {
                    "name": "Jean-Luc Picard, Luminary",
                    "count": 1,
                    "identifiers": { "scryfallId": "$cmdrId" }
                  }
                ],
                "mainBoard": [
                  {
                    "name": "Mythic Ship",
                    "count": 1,
                    "rarity": "mythic",
                    "identifiers": { "scryfallId": "11111111-2222-3333-4444-555555555555" }
                  }
                ]
              }
            }
        """.trimIndent()
        val cmdrLoaded = MtgjsonPreconRepository.parseMtgjsonDeckJson(
            cmdrDeckRaw,
            PreconDeckSummary("TRC", "FederationFleet_TRC", "Federation Fleet", "2026-11-13", "Commander Deck")
        )
        assertEquals("Jean-Luc Picard, Luminary", cmdrLoaded.spotlightCardName)
        assertEquals(
            "https://cards.scryfall.io/art_crop/front/9/0/$cmdrId.jpg",
            cmdrLoaded.spotlightArtCropUri
        )

        val starterRaw = """
            {
              "data": {
                "code": "FDN",
                "name": "Vampires",
                "type": "Starter Kit",
                "commander": [],
                "mainBoard": [
                  { "name": "Swamp", "count": 20, "types": ["Land"], "rarity": "common", "identifiers": { "scryfallId": "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee" } },
                  { "name": "Mythic Vampire", "count": 1, "supertypes": ["Legendary"], "types": ["Creature"], "rarity": "mythic", "identifiers": { "scryfallId": "ab123456-7890-1234-5678-9abcdef01234" } }
                ]
              }
            }
        """.trimIndent()
        val starterLoaded = MtgjsonPreconRepository.parseMtgjsonDeckJson(
            starterRaw,
            PreconDeckSummary("FDN", "Vampires_FDN", "Vampires", "2024-11-15", "Starter Kit")
        )
        assertEquals("Mythic Vampire", starterLoaded.spotlightCardName)
        assertEquals(
            "https://cards.scryfall.io/art_crop/front/a/b/ab123456-7890-1234-5678-9abcdef01234.jpg",
            starterLoaded.spotlightArtCropUri
        )
        assertEquals(null, MtgjsonPreconRepository.buildScryfallArtCropUri("not-a-uuid"))
    }
}
