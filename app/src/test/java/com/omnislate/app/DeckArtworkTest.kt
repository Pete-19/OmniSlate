package com.omnislate.app

import com.omnislate.app.data.local.OracleCard
import com.omnislate.app.domain.deck.DeckParseResult
import com.omnislate.app.domain.deck.DeckZone
import com.omnislate.app.domain.deck.ResolvedDeckCard
import com.omnislate.app.ui.deck.artworkUrls
import org.junit.Assert.assertEquals
import org.junit.Test

class DeckArtworkTest {
    @Test
    fun selectedPrintingsBothFacesAndAllZonesWithoutDuplicatesOrArbitraryUrls() {
        val base = "https://cards.scryfall.io/normal/"
        val card = OracleCard("sample", "Sample", null, 1.0, "Land", null, null, null,
            base + "default", base + "back", null)
        val entries = listOf(
            ResolvedDeckCard(card, 10, DeckZone.MAIN, customImageUri = base + "front"),
            ResolvedDeckCard(card, 1, DeckZone.SIDEBOARD, customImageUri = base + "front"),
            ResolvedDeckCard(card, 1, DeckZone.COMMANDER, customBackImageUri = base + "reverse")
        ) + listOf("file:///local", "http://cards.scryfall.io/b", "https://cards.scryfall.io.example/c",
            "https://cards.scryfall.io@example.com/d", "https://example.com").map {
            ResolvedDeckCard(card.copy(imageUriNormal = it), 1, DeckZone.MAIN)
        }
        val deck = DeckParseResult(resolvedCards = entries, unrecognizedCards = emptyList())
        assertEquals(listOf("front", "back", "default", "reverse").map { base + it }, deck.artworkUrls())
    }
}
