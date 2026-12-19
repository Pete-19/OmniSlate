package com.omnislate.app.ui.session

import com.omnislate.app.data.local.CardDao
import com.omnislate.app.data.local.OracleCard
import com.omnislate.app.domain.deck.DeckEditorEntry
import com.omnislate.app.domain.deck.DeckParseResult
import com.omnislate.app.domain.deck.DeckParser
import com.omnislate.app.domain.deck.DeckZone
import com.omnislate.app.domain.deck.resolveDeckNames
import com.omnislate.app.game.model.BattlefieldRow
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.ui.MainViewModel.Companion.OPPONENT_PLAYER_ID
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class MatchCardFactory(
    private val cardDao: CardDao,
    private val deckParser: DeckParser
) {
    suspend fun buildLocalSessionCardPool(
        ownerId: String,
        chosenCommanderName: String?,
        sessionEntries: List<DeckEditorEntry>,
        parsedDeck: DeckParseResult?,
        rawDeck: String
    ): List<CardInstance> {
        if (sessionEntries.isEmpty()) {
            val parsed = parsedDeck ?: deckParser.parse(rawDeck)
            return buildPlayerCardPoolFromParseResult(
                parsed = parsed,
                ownerId = ownerId,
                chosenCommanderName = chosenCommanderName
            )
        }

        val cardInstances = mutableListOf<CardInstance>()
        val hasExplicitCommanders = sessionEntries.any { it.zone == DeckZone.COMMANDER }
        val chosenCommanderTargets = parseCommanderNamesList(chosenCommanderName)
        val placedCommanderNames = mutableSetOf<String>()
        val missingCards = cardDao.resolveDeckNames(sessionEntries.filter { it.card == null }.map { it.name })
        for (entry in sessionEntries) {
            val resolvedCard = (entry.card ?: missingCards[entry.name])?.let { base ->
                if (!entry.customImageUri.isNullOrBlank()) {
                    base.copy(
                        imageUriNormal = entry.customImageUri,
                        backImageUri = entry.customBackImageUri ?: base.backImageUri
                    )
                } else {
                    base
                }
            }
            repeat(entry.quantity) {
                val lowerName = entry.name.trim().lowercase()
                val isCommanderInstance = when {
                    entry.zone == DeckZone.COMMANDER -> true
                    !hasExplicitCommanders &&
                        lowerName in chosenCommanderTargets &&
                        placedCommanderNames.add(lowerName) -> true
                    else -> false
                }
                val initialZone = when {
                    isCommanderInstance -> GameZone.COMMAND
                    entry.zone == DeckZone.SIDEBOARD -> GameZone.SIDEBOARD
                    else -> GameZone.LIBRARY
                }
                if (resolvedCard != null) {
                    cardInstances.add(
                        resolvedCard.toCardInstance(
                            ownerId = ownerId,
                            zone = initialZone,
                            isCommander = isCommanderInstance
                        )
                    )
                } else {
                    val guessedType = guessTypeLineForName(entry.name)
                    cardInstances.add(
                        CardInstance(
                            instanceId = UUID.randomUUID().toString(),
                            oracleId = "fallback_${entry.name.lowercase()}",
                            name = entry.name,
                            typeLine = guessedType,
                            power = if (guessedType.contains("Creature")) "3" else null,
                            toughness = if (guessedType.contains("Creature")) "3" else null,
                            imageUri = entry.customImageUri,
                            backImageUri = entry.customBackImageUri,
                            ownerId = ownerId,
                            controllerId = ownerId,
                            zone = initialZone,
                            row = BattlefieldRow.defaultRowForTypeLine(guessedType),
                            isCommander = isCommanderInstance
                        )
                    )
                }
            }
        }
        return cardInstances
    }

    fun parseCommanderNamesList(raw: String?): Set<String> {
        if (raw.isNullOrBlank()) return emptySet()
        return raw.split(" & ")
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()
    }

    suspend fun buildPlayerCardPoolFromParseResult(
        parsed: DeckParseResult,
        ownerId: String,
        chosenCommanderName: String?
    ): List<CardInstance> {
        val cardInstances = mutableListOf<CardInstance>()
        val hasExplicitCommanders = parsed.commanderCards.isNotEmpty() ||
            parsed.unrecognizedCards.any { it.zone == DeckZone.COMMANDER }
        val chosenCommanderTargets = parseCommanderNamesList(chosenCommanderName)
        val placedCommanderNames = mutableSetOf<String>()

        for (entry in parsed.resolvedCards) {
            repeat(entry.quantity) {
                val lowerName = entry.card.name.trim().lowercase()
                val isCommanderInstance = lowerName !in placedCommanderNames && (
                    entry.zone == DeckZone.COMMANDER ||
                        (!hasExplicitCommanders && lowerName in chosenCommanderTargets)
                    )
                val initialZone = when {
                    isCommanderInstance -> {
                        placedCommanderNames.add(lowerName)
                        GameZone.COMMAND
                    }
                    entry.zone == DeckZone.SIDEBOARD -> GameZone.SIDEBOARD
                    else -> GameZone.LIBRARY
                }
                cardInstances.add(
                    entry.card.toCardInstance(
                        ownerId = ownerId,
                        zone = initialZone,
                        isCommander = isCommanderInstance
                    )
                )
            }
        }

        for (unrecognized in parsed.unrecognizedCards) {
            repeat(unrecognized.quantity) {
                val lowerName = unrecognized.name.trim().lowercase()
                val isCommanderInstance = lowerName !in placedCommanderNames && (
                    unrecognized.zone == DeckZone.COMMANDER ||
                        (!hasExplicitCommanders && lowerName in chosenCommanderTargets)
                    )
                val initialZone = when {
                    isCommanderInstance -> {
                        placedCommanderNames.add(lowerName)
                        GameZone.COMMAND
                    }
                    unrecognized.zone == DeckZone.SIDEBOARD -> GameZone.SIDEBOARD
                    else -> GameZone.LIBRARY
                }
                val guessedType = guessTypeLineForName(unrecognized.name)
                cardInstances.add(
                    CardInstance(
                        instanceId = UUID.randomUUID().toString(),
                        oracleId = "fallback_${unrecognized.name.lowercase()}",
                        name = unrecognized.name,
                        typeLine = guessedType,
                        power = if (guessedType.contains("Creature")) "3" else null,
                        toughness = if (guessedType.contains("Creature")) "3" else null,
                        imageUri = null,
                        backImageUri = null,
                        allPartsJson = null,
                        ownerId = ownerId,
                        controllerId = ownerId,
                        zone = initialZone,
                        isCommander = isCommanderInstance,
                        row = BattlefieldRow.defaultRowForTypeLine(guessedType)
                    )
                )
            }
        }

        if (cardInstances.count { it.zone == GameZone.LIBRARY } < 10) {
            val names = listOf("Sol Ring", "Island", "Lightning Bolt")
            val templates = cardDao.resolveDeckNames(names).values.filterNotNull()
            repeat(6) { idx ->
                val template = templates.getOrNull(idx % 3)
                if (template != null) {
                    cardInstances.add(template.toCardInstance(ownerId, GameZone.LIBRARY))
                } else {
                    cardInstances.add(
                        CardInstance(
                            instanceId = UUID.randomUUID().toString(),
                            oracleId = "basic_island_$idx",
                            name = "Island",
                            typeLine = "Basic Land — Island",
                            ownerId = ownerId,
                            controllerId = ownerId,
                            zone = GameZone.LIBRARY,
                            row = BattlefieldRow.BACKLINE
                        )
                    )
                }
            }
        }

        return cardInstances
    }

    suspend fun buildGoldfishOpponentCards(
        ownerId: String = OPPONENT_PLAYER_ID
    ): List<CardInstance> = withContext(Dispatchers.IO) {
        val result = mutableListOf<CardInstance>()
        val commanderName = "Atraxa, Praetors' Voice"
        val oppLibraryNames = listOf(
            "Sol Ring", "Command Tower", "Arcane Signet", "Delver of Secrets",
            "Lightning Bolt", "Counterspell", "Swords to Plowshares",
            "Negate", "Island", "Mountain", "Plains", "Forest", "Swamp",
            "Island", "Mountain", "Plains"
        )
        val cards = cardDao.resolveDeckNames(oppLibraryNames + commanderName)
        val commanderOracle = cards[commanderName]
        if (commanderOracle != null) {
            result.add(commanderOracle.toCardInstance(ownerId, GameZone.COMMAND))
        } else {
            result.add(
                CardInstance(
                    instanceId = UUID.randomUUID().toString(),
                    oracleId = "opp_cmd_atraxa",
                    name = commanderName,
                    manaCost = "{G}{W}{U}{B}",
                    typeLine = "Legendary Creature — Phyrexian Angel Horror",
                    oracleText = "Flying, vigilance, deathtouch, lifelink\nAt the beginning of your end step, proliferate.",
                    power = "4",
                    toughness = "4",
                    ownerId = ownerId,
                    controllerId = ownerId,
                    zone = GameZone.COMMAND,
                    row = BattlefieldRow.FRONTLINE
                )
            )
        }

        for (name in oppLibraryNames) {
            val oracle = cards[name]
            if (oracle != null) {
                result.add(oracle.toCardInstance(ownerId, GameZone.LIBRARY))
            } else {
                result.add(
                    CardInstance(
                        instanceId = UUID.randomUUID().toString(),
                        oracleId = "opp_lib_${name.lowercase()}",
                        name = name,
                        typeLine = guessTypeLineForName(name),
                        ownerId = ownerId,
                        controllerId = ownerId,
                        zone = GameZone.LIBRARY,
                        row = BattlefieldRow.defaultRowForTypeLine(guessTypeLineForName(name))
                    )
                )
            }
        }
        result
    }

    private fun guessTypeLineForName(name: String): String {
        val lower = name.lowercase()
        return when {
            lower.contains("island") || lower.contains("mountain") ||
                lower.contains("plains") || lower.contains("forest") ||
                lower.contains("swamp") || lower.contains("tower") -> "Land"
            lower.contains("ring") || lower.contains("signet") -> "Artifact"
            lower.contains("bolt") || lower.contains("counterspell") ||
                lower.contains("negate") || lower.contains("swords") -> "Instant"
            else -> "Legendary Creature — Avatar"
        }
    }
}

internal fun OracleCard.toCardInstance(
    ownerId: String,
    zone: GameZone,
    isCommander: Boolean = zone == GameZone.COMMAND,
    instanceId: String = UUID.randomUUID().toString()
): CardInstance {
    return CardInstance(
        instanceId = instanceId,
        oracleId = oracleId,
        name = name,
        manaCost = manaCost,
        typeLine = typeLine,
        oracleText = oracleText,
        power = power,
        toughness = toughness,
        imageUri = imageUriNormal,
        backImageUri = backImageUri,
        allPartsJson = allPartsJson,
        ownerId = ownerId,
        controllerId = ownerId,
        zone = zone,
        isCommander = isCommander,
        row = BattlefieldRow.defaultRowForTypeLine(typeLine)
    )
}
