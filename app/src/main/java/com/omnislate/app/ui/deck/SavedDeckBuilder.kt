package com.omnislate.app.ui.deck

import com.omnislate.app.data.network.PublicDeckSummary
import com.omnislate.app.data.network.fromEditorEntries
import com.omnislate.app.data.persistence.SavedDeck
import com.omnislate.app.data.persistence.UserDeckBackupManager
import com.omnislate.app.domain.deck.DeckEditorEntry
import com.omnislate.app.domain.deck.DeckParseResult
import com.omnislate.app.domain.deck.DeckZone
import java.util.UUID

internal fun DeckParseResult.commanderNameOrFallback(previous: String? = null): String? {
    val explicit = (commanderCards.map { it.card.name } +
        unrecognizedCards.filter { it.zone == DeckZone.COMMANDER }.map { it.name })
        .distinctBy { it.lowercase() }
    return explicit.takeIf { it.isNotEmpty() }?.joinToString(" & ")
        ?: previous
        ?: resolvedCards.firstOrNull { it.card.typeLine.contains("Legendary", ignoreCase = true) }?.card?.name
}

/** Shared by editor saves and imports. Replacing a deck preserves its ID, cover and theme. */
internal fun buildSavedDeck(
    name: String,
    rawContent: String,
    formatLabel: String,
    commanderName: String?,
    cardCount: Int,
    entries: List<DeckEditorEntry>,
    existingDeck: SavedDeck?,
    cover: Pair<String?, String?> = UserDeckBackupManager.extractCoverCardMetadata(rawContent)
): SavedDeck {
    val summary = PublicDeckSummary.fromEditorEntries(
        deckName = name,
        formatLabel = formatLabel,
        entries = entries
    )
    val spotlightUri = summary.commanderImageUri
        ?: entries.firstOrNull { it.card?.imageUriNormal != null }?.card?.imageUriNormal
    val (embeddedCoverName, embeddedCoverUri) = cover
    return SavedDeck(
        deckId = existingDeck?.deckId ?: UUID.randomUUID().toString().take(8),
        name = name,
        commanderName = commanderName,
        rawContent = rawContent,
        formatLabel = formatLabel,
        cardCount = cardCount,
        commanderImageUri = spotlightUri,
        colorIdentity = summary.colorIdentity,
        averageCmc = summary.averageCmc,
        mainboardCount = summary.mainboardCount,
        sideboardCount = summary.sideboardCount,
        creatureCount = summary.creatureCount,
        spellCount = summary.spellCount,
        artifactEnchantmentCount = summary.artifactEnchantmentCount,
        landCount = summary.landCount,
        coverCardName = existingDeck?.coverCardName ?: embeddedCoverName,
        coverCardImageUri = existingDeck?.coverCardImageUri ?: embeddedCoverUri,
        preferredTabletopThemeId = existingDeck?.preferredTabletopThemeId,
        preferredPlaymatPattern = existingDeck?.preferredPlaymatPattern,
        preferredCardSleeveId = existingDeck?.preferredCardSleeveId,
        preferredCustomThemeSlotId = existingDeck?.preferredCustomThemeSlotId
    )
}
