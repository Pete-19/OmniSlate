package com.omnislate.app.ui.session

import com.omnislate.app.data.persistence.SavedDeck
import com.omnislate.app.domain.deck.DeckParseResult
import com.omnislate.app.domain.deck.DeckParser
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.MatchState
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.ui.MainViewModel.Companion.LOCAL_PLAYER_ID
import com.omnislate.app.ui.MainViewModel.Companion.OPPONENT_PLAYER_ID

internal data class MatchSetup(val players: List<PlayerState>, val cards: List<CardInstance>)

/** Selects practice opponents and builds card pools without touching session state or saves. */
internal suspend fun preparePracticeMatch(
    parsed: DeckParseResult,
    savedDecks: List<SavedDeck>,
    selectedOpponentDeckId: String?,
    chosenCommanderName: String?,
    startingLife: Int,
    playerCount: Int,
    deckParser: DeckParser,
    cardFactory: MatchCardFactory,
    onLoadingDeck: (String) -> Unit
): MatchSetup {
    val candidateSavedDecks = savedDecks.filter { it.rawContent.isNotBlank() }
    val assignedOpponentDeck = savedDecks.firstOrNull {
        it.deckId == selectedOpponentDeckId
    }
    val unassignedRandomPool = if (assignedOpponentDeck != null && candidateSavedDecks.size > 1) {
        (candidateSavedDecks.filter { it.deckId != assignedOpponentDeck.deckId }.shuffled() +
            listOf(assignedOpponentDeck)).toMutableList()
    } else {
        candidateSavedDecks.shuffled().toMutableList()
    }
    val opponentSeatDecks: List<SavedDeck?> = (1 until playerCount).mapIndexed { oppIdx, _ ->
        if (oppIdx == 0 && assignedOpponentDeck != null) {
            assignedOpponentDeck
        } else if (unassignedRandomPool.isNotEmpty()) {
            unassignedRandomPool.removeAt(0)
        } else if (candidateSavedDecks.isNotEmpty()) {
            candidateSavedDecks.random()
        } else {
            null
        }
    }

    val localPlayer = PlayerState(
        playerId = LOCAL_PLAYER_ID,
        name = "You",
        life = startingLife,
        seatColorIndex = 0
    )
    val opponentPlayers = (1 until playerCount).mapIndexed { oppIdx, seatIndex ->
        val seatId = if (seatIndex == 1) OPPONENT_PLAYER_ID else "player_${seatIndex + 1}"
        val deckShortName = opponentSeatDecks[oppIdx]?.name?.trim()?.take(20)
        val seatName = when {
            !deckShortName.isNullOrBlank() && playerCount == 2 -> deckShortName
            !deckShortName.isNullOrBlank() -> "P${seatIndex + 1} · $deckShortName"
            playerCount == 2 -> "Goldfish Opponent"
            else -> "Goldfish P${seatIndex + 1}"
        }
        PlayerState(
            playerId = seatId,
            name = seatName,
            life = startingLife,
            seatColorIndex = seatIndex % 4
        )
    }
    val allPlayers = listOf(localPlayer) + opponentPlayers

    val cardInstances = mutableListOf<CardInstance>()
    cardInstances.addAll(
        cardFactory.buildPlayerCardPoolFromParseResult(
            parsed = parsed,
            ownerId = LOCAL_PLAYER_ID,
            chosenCommanderName = chosenCommanderName
        )
    )

    // Build each opponent's board & library from its assigned or randomly selected saved deck
    // (may include the player's own deck; mirrors active deck if no saved decks exist yet)
    val parsedOpponentCache = mutableMapOf<String, DeckParseResult>()
    opponentPlayers.forEachIndexed { oppIdx, opp ->
        val seatDeck = opponentSeatDecks[oppIdx]
        if (seatDeck != null) {
            onLoadingDeck(seatDeck.name)
        }
        val oppCards = if (seatDeck != null) {
            val oppParsed = parsedOpponentCache.getOrPut(seatDeck.deckId) {
                deckParser.parse(seatDeck.rawContent)
            }
            cardFactory.buildPlayerCardPoolFromParseResult(
                parsed = oppParsed,
                ownerId = opp.playerId,
                chosenCommanderName = seatDeck.commanderName
            )
        } else if (parsed.resolvedCards.isNotEmpty() || parsed.unrecognizedCards.isNotEmpty()) {
            cardFactory.buildPlayerCardPoolFromParseResult(
                parsed = parsed,
                ownerId = opp.playerId,
                chosenCommanderName = chosenCommanderName
            )
        } else {
            cardFactory.buildGoldfishOpponentCards(ownerId = opp.playerId)
        }
        cardInstances.addAll(oppCards)
    }

    return MatchSetup(allPlayers, cardInstances)
}

internal fun prepareRestart(
    current: MatchState,
    startingLifeOverride: Int?,
    localSeatId: String,
    localChosenCmdTargets: Set<String>
): MatchSetup {
    val hasCommanders = current.cards.any { it.zone == GameZone.COMMAND } ||
        current.players.any { it.commanderCastCount > 0 }
    val defaultLife = startingLifeOverride ?: if (hasCommanders) 40 else 20

    val players = current.players.map { player ->
        PlayerState(
            playerId = player.playerId,
            name = player.name,
            life = defaultLife,
            friendCode = player.friendCode,
            seatColorIndex = player.seatColorIndex
        )
    }

    val cards = mutableListOf<CardInstance>()
    for (player in current.players) {
        val ownedNonTokens = current.cards.filter { it.ownerId == player.playerId && !it.isToken }
        val hasTaggedCommanders = ownedNonTokens.any { it.isCommander || it.zone == GameZone.COMMAND }
        var placedFallbackCmd = hasTaggedCommanders
        val placedLocalCmds = mutableSetOf<String>()
        for (card in ownedNonTokens) {
            val lowerName = card.name.trim().lowercase()
            val isCmd = when {
                card.isCommander || card.zone == GameZone.COMMAND -> true
                !hasTaggedCommanders && player.playerId == localSeatId &&
                    lowerName in localChosenCmdTargets && lowerName !in placedLocalCmds -> {
                    placedLocalCmds.add(lowerName)
                    placedFallbackCmd = true
                    true
                }
                !placedFallbackCmd && hasCommanders &&
                    card.typeLine.contains("Legendary", ignoreCase = true) &&
                    (card.typeLine.contains("Creature", ignoreCase = true) ||
                        card.typeLine.contains("Planeswalker", ignoreCase = true)) -> {
                    placedFallbackCmd = true
                    true
                }
                else -> false
            }
            val targetZone = when {
                isCmd -> GameZone.COMMAND
                card.zone == GameZone.SIDEBOARD -> GameZone.SIDEBOARD
                else -> GameZone.LIBRARY
            }
            cards.add(card.copy(zone = targetZone, isCommander = isCmd))
        }
    }
    return MatchSetup(players, cards)
}
