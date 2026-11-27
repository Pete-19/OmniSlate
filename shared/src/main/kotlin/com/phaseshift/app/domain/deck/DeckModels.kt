package com.phaseshift.app.domain.deck

enum class DeckZone {
    MAIN,
    SIDEBOARD,
    COMMANDER
}

enum class DeckFormat(val displayName: String) {
    PLAINTEXT("MTGA / Moxfield / Archidekt Plaintext"),
    COCKATRICE_XML("Cockatrice XML (.cod)"),
    MTGO_XML("MTGO XML (.dek)"),
    MWDECK("Magic Workstation (.mwDeck / .dec)"),
    JSON("JSON Deck (.json)"),
    CSV("CSV Deck (.csv)")
}

data class RawDeckEntry(
    val quantity: Int,
    val cardName: String,
    val zone: DeckZone,
    val setCode: String? = null,
    val collectorNumber: String? = null,
    val setName: String? = null,
    val customImageUri: String? = null,
    val customBackImageUri: String? = null
)

data class UnrecognizedDeckCard(
    val name: String,
    val quantity: Int,
    val zone: DeckZone
)
