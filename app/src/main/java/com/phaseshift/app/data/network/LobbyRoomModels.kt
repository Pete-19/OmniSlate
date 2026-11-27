package com.phaseshift.app.data.network

import com.phaseshift.app.domain.deck.DeckEditorEntry
import com.phaseshift.app.domain.deck.DeckZone
import com.phaseshift.app.game.model.CardInstance
import com.phaseshift.app.game.model.GameZone
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

@Serializable
enum class StartingPlayerRule(val label: String) {
    RANDOM("Random Roll"),
    HOST("Host First"),
    SEAT("Specific Seat"),
    LAST_LOSER("Last Game's Loser")
}

@Serializable
enum class RoomPhase {
    PRE_MATCH,
    IN_MATCH,
    POST_MATCH
}

@Serializable
data class PublicDeckSummary(
    val deckName: String,
    val formatLabel: String = "Commander",
    val mainboardCount: Int = 0,
    val commanderCount: Int = 0,
    val sideboardCount: Int = 0,
    val commanderNames: List<String> = emptyList(),
    val commanderImageUri: String? = null,
    val commanderBackImageUri: String? = null,
    val commanderManaCost: String? = null,
    val commanderTypeLine: String? = null,
    val commanderOracleText: String? = null,
    val commanderPower: String? = null,
    val commanderToughness: String? = null,
    val colorIdentity: List<String> = emptyList(),
    val creatureCount: Int = 0,
    val spellCount: Int = 0,
    val artifactEnchantmentCount: Int = 0,
    val landCount: Int = 0,
    val averageCmc: Float = 0f,
    val cardListLines: List<String> = emptyList()
) {
    val totalMainAndCommander: Int
        get() = mainboardCount + commanderCount

    companion object {
        private val SYMBOL_REGEX = Regex("""\{([^}]+)\}""")
        private val WUBRG_ORDER = listOf("W", "U", "B", "R", "G")

        fun estimateManaValue(manaCost: String?): Int {
            if (manaCost.isNullOrBlank()) return 0
            var total = 0
            for (match in SYMBOL_REGEX.findAll(manaCost)) {
                val token = match.groupValues[1].trim().uppercase()
                val numeric = token.toIntOrNull()
                total += when {
                    numeric != null -> numeric
                    token == "X" || token == "Y" || token == "Z" || token == "0" -> 0
                    token.startsWith("2/") -> 2
                    else -> 1
                }
            }
            return total
        }

        fun fromCardPool(
            deckName: String,
            formatLabel: String,
            cards: List<CardInstance>
        ): PublicDeckSummary {
            val commanders = cards.filter { it.zone == GameZone.COMMAND }
            val sideboard = cards.filter { it.zone == GameZone.SIDEBOARD }
            val mainboard = cards.filter { it.zone != GameZone.COMMAND && it.zone != GameZone.SIDEBOARD }
            val playable = commanders + mainboard

            val primaryCmd = commanders.firstOrNull()
            val colorsFound = mutableSetOf<String>()
            for (card in playable) {
                val combined = "${card.manaCost.orEmpty()} ${card.oracleText.orEmpty()}"
                for (match in SYMBOL_REGEX.findAll(combined)) {
                    val token = match.groupValues[1].uppercase()
                    for (c in WUBRG_ORDER) {
                        if (token.contains(c)) colorsFound.add(c)
                    }
                }
            }
            val orderedColors = WUBRG_ORDER.filter { it in colorsFound }
                .ifEmpty { if (playable.isNotEmpty()) listOf("C") else emptyList() }

            var creatures = 0
            var lands = 0
            var spells = 0
            var artEnchOther = 0
            var nonLandCmcSum = 0
            var nonLandCount = 0

            for (card in playable) {
                val lower = card.typeLine.lowercase()
                val isLand = lower.contains("land")
                when {
                    isLand -> lands++
                    lower.contains("creature") -> creatures++
                    lower.contains("instant") || lower.contains("sorcery") -> spells++
                    else -> artEnchOther++
                }
                if (!isLand) {
                    nonLandCmcSum += estimateManaValue(card.manaCost)
                    nonLandCount++
                }
            }

            val avgCmc = if (nonLandCount > 0) {
                ((nonLandCmcSum.toFloat() / nonLandCount.toFloat()) * 100f).roundToInt() / 100f
            } else {
                0f
            }

            val groupedMain = playable
                .groupBy { it.name }
                .entries
                .sortedBy { it.key }
                .map { (name, list) ->
                    val prefix = if (list.any { it.zone == GameZone.COMMAND }) "[CMDR] " else ""
                    "${list.size}x $prefix$name"
                }

            return PublicDeckSummary(
                deckName = deckName.trim().ifEmpty { "Loaded Deck" },
                formatLabel = formatLabel,
                mainboardCount = mainboard.size,
                commanderCount = commanders.size,
                sideboardCount = sideboard.size,
                commanderNames = commanders.map { it.name }.distinct(),
                commanderImageUri = primaryCmd?.imageUri ?: playable.firstOrNull { it.imageUri != null }?.imageUri,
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
                averageCmc = avgCmc,
                cardListLines = groupedMain
            )
        }

        fun fromEditorEntries(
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
                for (match in SYMBOL_REGEX.findAll(combined)) {
                    val token = match.groupValues[1].uppercase()
                    for (c in WUBRG_ORDER) {
                        if (token.contains(c)) colorsFound.add(c)
                    }
                }
            }
            val orderedColors = WUBRG_ORDER.filter { it in colorsFound }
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
                    val cmc = entry.card?.cmc ?: estimateManaValue(entry.card?.manaCost).toDouble()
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
    }
}

@Serializable
enum class ResumeSeatVerification(val label: String) {
    NONE(""),
    VERIFIED("Verified"),
    HOST_NEWER("Will Sync"),
    GUEST_NEWER("Newer Save"),
    MATCH_MISMATCH("Wrong Match"),
    IDENTITY_CONFLICT("Seat Conflict")
}

@Serializable
data class RoomSeatInfo(
    val seatPlayerId: String,
    val displayName: String,
    val friendCode: String? = null,
    val isHost: Boolean = false,
    val isConnected: Boolean = false,
    val isReady: Boolean = false,
    val highRollResult: Int? = null,
    val deckSummary: PublicDeckSummary? = null,
    val transportLabel: String? = null,
    val seatColorIndex: Int = 0,
    val resumeVerification: ResumeSeatVerification = ResumeSeatVerification.NONE,
    val reportedSaveVersion: Long? = null,
    val reportedSaveTurn: Int? = null,
    val reportedSaveTimestamp: Long? = null
)

@Serializable
data class RoomChatMessage(
    val id: String,
    val senderName: String,
    val text: String,
    val isSystemEvent: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
    val senderSeatId: String? = null,
    val matchElapsedSeconds: Long? = null
)

@Serializable
data class LobbyRoomState(
    val roomId: String,
    val phase: RoomPhase = RoomPhase.PRE_MATCH,
    val startingLife: Int = 40,
    val startingHandSize: Int = 7,
    val startingPlayerRule: StartingPlayerRule = StartingPlayerRule.RANDOM,
    val designatedFirstPlayerId: String? = null,
    val openDecklists: Boolean = false,
    val allowUndo: Boolean = true,
    val allowUndoDuringOtherTurns: Boolean = true,
    val seats: List<RoomSeatInfo> = emptyList(),
    val gamesPlayed: Int = 0,
    val winCountsBySeat: Map<String, Int> = emptyMap(),
    val lastWinnerSeatId: String? = null,
    val lastLoserSeatId: String? = null,
    val chatLog: List<RoomChatMessage> = emptyList(),
    val updatedTimestamp: Long = System.currentTimeMillis(),
    val hostSeatPlayerId: String = "player_1",
    val resumedMatchId: String? = null,
    val resumedStateVersion: Long = 0L,
    val resumedTurnNumber: Int = 0,
    val resumedLastUpdatedTimestamp: Long = 0L,
    val resumeWarningMessage: String? = null
) {
    fun effectiveHostSeatId(): String =
        seats.firstOrNull { it.isHost }?.seatPlayerId ?: hostSeatPlayerId
}
