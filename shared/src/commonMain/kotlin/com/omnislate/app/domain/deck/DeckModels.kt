package com.omnislate.app.domain.deck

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

enum class DeckExportFormat(
    val displayName: String,
    val fileExtension: String,
    val mimeType: String,
    val description: String
) {
    PLAINTEXT_FULL(
        displayName = "MTGA / Moxfield Plaintext",
        fileExtension = "txt",
        mimeType = "text/plain",
        description = "Standard decklist with set codes & printing metadata"
    ),
    PLAINTEXT_SIMPLE(
        displayName = "Simple Card List",
        fileExtension = "txt",
        mimeType = "text/plain",
        description = "Clean quantities & names for Moxfield, Archidekt, or chat"
    ),
    COCKATRICE_XML(
        displayName = "Cockatrice XML",
        fileExtension = "cod",
        mimeType = "application/xml",
        description = "Cockatrice .cod file with zones, sets & custom art URLs"
    ),
    MTGO_XML(
        displayName = "MTGO Deck XML",
        fileExtension = "dek",
        mimeType = "application/xml",
        description = "Magic Online .dek XML format"
    ),
    CSV(
        displayName = "CSV Spreadsheet",
        fileExtension = "csv",
        mimeType = "text/csv",
        description = "Compatible with ManaBox, Archidekt & spreadsheet apps"
    ),
    JSON(
        displayName = "JSON Deck",
        fileExtension = "json",
        mimeType = "application/json",
        description = "Structured JSON export with zones & printing info"
    )
}
