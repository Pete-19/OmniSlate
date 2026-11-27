package com.phaseshift.app.data.network

import com.phaseshift.app.domain.deck.DeckEditorEntry
import com.phaseshift.app.domain.deck.DeckZone
import kotlin.math.roundToInt

private val DECK_SUMMARY_SYMBOL_REGEX = Regex("""\{([^}]+)\}""")
private val DECK_SUMMARY_WUBRG_ORDER = listOf("W", "U", "B", "R", "G")

fun PublicDeckSummary.Companion.fromEditorEntries(
    deckName: String,
    formatLabel: String,
    entries: List<DeckEditorEntry>
): PublicDeckSummary {
    val commanders = entries.filter { it.zone == DeckZone.COMMANDER }
    val sideboard = entries.filter { it.zone == DeckZone.SIDEBOARD }
    val mainboard = entries.filter { it.zone == DeckZone.MAIN }
    val playable = commanders + mainboard

    val primaryCmd = commanders.firstOrNull()?.card
        ?: playable.firstOrNull { it.card?.typeLine?.contains("Legendary", ignoreCase = true) == true }?.card

    val colorsFound = mutableSetOf<String>()
    for (entry in playable) {
        val card = entry.card ?: continue
        val combined = "${card.manaCost.orEmpty()} ${card.oracleText.orEmpty()}"
        for (match in DECK_SUMMARY_SYMBOL_REGEX.findAll(combined)) {
            val token = match.groupValues[1].uppercase()
            for (c in DECK_SUMMARY_WUBRG_ORDER) {
                if (token.contains(c)) colorsFound.add(c)
            }
        }
    }
    val orderedColors = DECK_SUMMARY_WUBRG_ORDER.filter { it in colorsFound }
        .ifEmpty { if (playable.isNotEmpty()) listOf("C") else emptyList() }

    var creatures = 0
    var lands = 0
    var spells = 0
    var artEnchOther = 0
    var nonLandCmcSum = 0.0
    var nonLandCount = 0

    for (entry in playable) {
        val qty = entry.quantity
        val lower = entry.card?.typeLine?.lowercase().orEmpty()
        val isLand = lower.contains("land")
        when {
            isLand -> lands += qty
            lower.contains("creature") -> creatures += qty
            lower.contains("instant") || lower.contains("sorcery") -> spells += qty
            else -> artEnchOther += qty
        }
        if (!isLand) {
            val cmc = entry.card?.cmc ?: PublicDeckSummary.estimateManaValue(entry.card?.manaCost).toDouble()
            nonLandCmcSum += cmc * qty
            nonLandCount += qty
        }
    }

    val avgCmc = if (nonLandCount > 0) {
        ((nonLandCmcSum.toFloat() / nonLandCount.toFloat()) * 100f).roundToInt() / 100f
    } else {
        0f
    }

    return PublicDeckSummary(
        deckName = deckName.trim().ifEmpty { "Loaded Deck" },
        formatLabel = formatLabel,
        mainboardCount = mainboard.sumOf { it.quantity },
        commanderCount = commanders.sumOf { it.quantity },
        sideboardCount = sideboard.sumOf { it.quantity },
        commanderNames = commanders.map { it.name }.distinct(),
        commanderImageUri = primaryCmd?.imageUriNormal
            ?: playable.firstOrNull { it.card?.imageUriNormal != null }?.card?.imageUriNormal,
        commanderBackImageUri = primaryCmd?.backImageUri,
        commanderManaCost = primaryCmd?.manaCost,
        commanderTypeLine = primaryCmd?.typeLine,
        commanderOracleText = primaryCmd?.oracleText,
        commanderPower = primaryCmd?.power,
        commanderToughness = primaryCmd?.toughness,
        colorIdentity = orderedColors,
        creatureCount = creatures,
        spellCount = spells,
        artifactEnchantmentCount = artEnchOther,
        landCount = lands,
        averageCmc = avgCmc
    )
}
