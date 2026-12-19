package com.omnislate.app.ui

import com.omnislate.app.game.model.CardInstance

internal data class BattlefieldVisualGroup(
    val primaryCard: CardInstance,
    val stackedCards: List<CardInstance>,
    val attachedCards: List<CardInstance>
) {
    val stackCount: Int get() = stackedCards.size
}

internal fun CardInstance.isLandCard(): Boolean {
    return !isFaceDown && typeLine.contains("Land", ignoreCase = true)
}

internal fun CardInstance.isPermanentCard(): Boolean {
    val lower = typeLine.lowercase()
    return lower.contains("land") ||
        lower.contains("creature") ||
        lower.contains("artifact") ||
        lower.contains("enchantment") ||
        lower.contains("planeswalker") ||
        lower.contains("battle")
}

internal fun partitionBacklineCards(
    cards: List<CardInstance>
): Pair<List<CardInstance>, List<CardInstance>> {
    val (lands, others) = cards.partition { it.isLandCard() }
    return lands.sortedWith(
        compareBy<CardInstance>({ if (it.isFaceDown) it.instanceId else it.name.lowercase() }, { it.isTapped })
    ) to others.sortedWith(
        compareBy<CardInstance>({ if (it.isFaceDown) it.instanceId else it.name.lowercase() }, { it.isTapped })
    )
}

/**
 * Groups identical basic/unmodified lands and identical unmodified tokens into compact Cockatrice stacks,
 * and nests Aura/Equipment cards (`attachedToCardId`) underneath their host permanent.
 *
 * Untapped stacks ALWAYS precede tapped stacks for the same card so tapping stacked lands keeps
 * the remaining untapped stack pinned in the exact tap spot while tapped lands slide over.
 */
internal fun groupBattlefieldCards(
    laneCards: List<CardInstance>,
    allControllerBattlefield: List<CardInstance>,
    arrowCardIds: Set<String>
): List<BattlefieldVisualGroup> {
    val controllerIds = allControllerBattlefield.map { it.instanceId }.toSet()
    val attachmentsByHost = allControllerBattlefield
        .filter { it.attachedToCardId != null && it.attachedToCardId in controllerIds }
        .groupBy { it.attachedToCardId!! }

    // Exclude cards that are currently tucked under a valid host permanent on the board
    val rootCards = laneCards.filter { card ->
        card.attachedToCardId == null || card.attachedToCardId !in controllerIds
    }

    fun canStack(card: CardInstance): Boolean {
        if (card.instanceId in arrowCardIds) return false
        if (attachmentsByHost[card.instanceId]?.isNotEmpty() == true) return false
        if (card.counters.isNotEmpty()) return false
        if (card.powerMod != 0 || card.toughnessMod != 0) return false
        if (!card.annotation.isNullOrBlank()) return false
        if (card.doesNotUntap || card.isFaceDown) return false
        return card.isLandCard() || card.isToken
    }

    val result = mutableListOf<BattlefieldVisualGroup>()
    // Preserve first-seen base card order while keeping untapped cards before tapped cards per base key
    val stackPairs = LinkedHashMap<String, Pair<MutableList<CardInstance>, MutableList<CardInstance>>>()

    for (card in rootCards) {
        if (canStack(card)) {
            val baseKey = "${card.name.lowercase()}|${card.isToken}|${card.power}|${card.toughness}|${card.isTransformed}"
            val pair = stackPairs.getOrPut(baseKey) { mutableListOf<CardInstance>() to mutableListOf<CardInstance>() }
            if (card.isTapped) {
                pair.second.add(card)
            } else {
                pair.first.add(card)
            }
        } else {
            result.add(
                BattlefieldVisualGroup(
                    primaryCard = card,
                    stackedCards = listOf(card),
                    attachedCards = attachmentsByHost[card.instanceId].orEmpty()
                )
            )
        }
    }

    for ((_, pair) in stackPairs) {
        val (untapped, tapped) = pair
        if (untapped.isNotEmpty()) {
            result.add(
                BattlefieldVisualGroup(
                    primaryCard = untapped.first(),
                    stackedCards = untapped,
                    attachedCards = emptyList()
                )
            )
        }
        if (tapped.isNotEmpty()) {
            result.add(
                BattlefieldVisualGroup(
                    primaryCard = tapped.first(),
                    stackedCards = tapped,
                    attachedCards = emptyList()
                )
            )
        }
    }

    return result
}
