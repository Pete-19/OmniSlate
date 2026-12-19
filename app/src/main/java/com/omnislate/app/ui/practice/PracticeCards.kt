package com.omnislate.app.ui.practice

import com.omnislate.app.data.local.OracleCard
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.ui.session.toCardInstance

internal const val GRIFFIN = "Wild Griffin"
internal const val PLAINS = "Plains"
internal const val MOUNTAIN = "Mountain"
internal const val TITHE = "Mana Tithe"
internal const val SALVE = "Healing Salve"
internal const val SHOCK = "Shock"

/** One copy per name in these exercises. Instance IDs stay stable when replaying a checkpoint. */
internal class PracticeCards private constructor(private val rows: Map<String, OracleCard>) {
    val ready get() = names.all(rows::containsKey)

    fun card(name: String, owner: String, zone: GameZone) =
        rows.getValue(name).toCardInstance(owner, zone, instanceId = name)

    companion object {
        val names = listOf(PLAINS, GRIFFIN, MOUNTAIN, TITHE, SALVE, SHOCK)

        fun from(cards: List<OracleCard>): PracticeCards {
            val matches = cards.filter { card ->
                card.oracleId.isNotBlank() && !card.typeLine.contains("Token") && when (card.name) {
                    PLAINS, MOUNTAIN -> card.typeLine.contains("Land")
                    GRIFFIN -> card.typeLine.contains("Creature") && card.power == "2" && card.toughness == "2"
                    TITHE, SALVE -> card.typeLine.contains("Instant") && card.manaCost == "{W}"
                    SHOCK -> card.typeLine.contains("Instant") && card.manaCost == "{R}"
                    else -> false
                }
            }
            return PracticeCards(matches.associateBy { it.name })
        }
    }
}
