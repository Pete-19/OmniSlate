package com.omnislate.app

import com.omnislate.app.game.model.GameAction
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.TurnPhase
import com.omnislate.app.ui.practice.SALVE
import com.omnislate.app.ui.practice.SHOCK
import com.omnislate.app.ui.practice.PracticeMove.*
import com.omnislate.app.ui.practice.PracticeStep
import com.omnislate.app.ui.practice.TITHE
import com.omnislate.app.ui.practice.PracticeRound
import com.omnislate.app.ui.practice.PracticeTopic
import com.omnislate.app.ui.practice.GRIFFIN
import com.omnislate.app.ui.practice.PracticeCards
import com.omnislate.app.ui.practice.MOUNTAIN
import com.omnislate.app.data.local.OracleCard
import com.omnislate.app.ui.practice.PracticeRound.Companion.PLAYER
import com.omnislate.app.ui.practice.PracticeRound.Companion.OPPONENT
import com.omnislate.app.ui.practice.PLAINS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

private fun fixture(name: String, type: String, cost: String? = null, stats: String? = null) = OracleCard(
    oracleId = "id-$name", name = name, typeLine = type, manaCost = cost, cmc = 0.0, oracleText = "Text for $name",
    power = stats, toughness = stats, imageUriNormal = "test://$name", backImageUri = null, allPartsJson = null
)

private val rows = listOf(
    fixture(PLAINS, "Basic Land — Plains"), fixture(MOUNTAIN, "Basic Land — Mountain"),
    fixture(GRIFFIN, "Creature — Griffin", "{2}{W}", "2"), fixture(TITHE, "Instant", "{W}"),
    fixture(SALVE, "Instant", "{W}"), fixture(SHOCK, "Instant", "{R}")
)
internal val practiceCards = PracticeCards.from(rows)

class PracticeTopicsTest {
    private val stack = PracticeRound(practiceCards, PracticeTopic.STACK)
    private val hand = stack.perform(LAND).perform(WHITE).perform(OPEN_HAND)

    @Test
    fun needsEveryCardAndUsesTheCatalogPrintingsAndText() {
        for (missing in rows) {
            assertEquals(false, PracticeCards.from(rows - missing).ready)
        }
        assertEquals(false, PracticeCards.from(rows.dropLast(1) + fixture(SHOCK, "Token", "{R}")).ready)
        assertTrue(practiceCards.ready)
        val cards = PracticeTopic.entries.flatMap { PracticeRound(practiceCards, it).board.cards }
            .distinctBy { it.oracleId }
        assertEquals(rows.size, cards.size)
        for (row in rows) {
            val instance = cards.single { it.oracleId == row.oracleId }
            assertEquals(row.name, instance.name)
            assertEquals(row.imageUriNormal, instance.imageUri)
            assertEquals(row.oracleText, instance.oracleText)
            assertEquals(row.manaCost, instance.manaCost)
        }
    }

    @Test
    fun targetingOnlyAcceptsTheHighlightedSourceAndSeat() {
        val start = PracticeRound(practiceCards, PracticeTopic.TARGETS)
        val tapped = start.dispatch(GameAction.AdvancePhase(targetPhase = TurnPhase.ATTACKERS))
            .dispatch(GameAction.TapCard(GRIFFIN))
        assertSame(tapped, tapped.dispatch(GameAction.AddArrow("a", PLAINS, "PLAYER_$OPPONENT")))
        assertSame(tapped, tapped.dispatch(GameAction.AddArrow("a", GRIFFIN, "PLAYER_$PLAYER")))
        val aimed = tapped.dispatch(GameAction.AddArrow("a", GRIFFIN, "PLAYER_$OPPONENT"))
        assertEquals("PLAYER_$OPPONENT", aimed.board.arrows.single().targetId)
        assertSame(aimed, aimed.perform(DAMAGE))
        val cleared = aimed.dispatch(GameAction.ClearAllArrows())
        assertTrue(cleared.board.arrows.isEmpty())
        val done = cleared.dispatch(GameAction.AdvancePhase(targetPhase = TurnPhase.DAMAGE))
        assertEquals(TurnPhase.DAMAGE, done.board.currentPhase)
        assertEquals(20, done.board.playerById(OPPONENT)!!.life)
        assertEquals(null, done.step)
    }

    @Test
    fun manaPoolAndHandAreIndependentControls() {
        val mana = stack.dispatch(GameAction.TapCard(PLAINS))
        assertTrue(mana.board.playerById(PLAYER)!!.manaPool.isEmpty())
        assertSame(mana, mana.dispatch(GameAction.UpdateManaPool(PLAYER, "R", 1)))
        assertSame(mana, mana.dispatch(GameAction.UpdateManaPool(OPPONENT, "W", 1)))
        val added = mana.dispatch(GameAction.UpdateManaPool(PLAYER, "W", 1))
        assertEquals(1, added.board.playerById(PLAYER)!!.manaPool["W"])
        assertTrue(added.handCollapsed)
        assertSame(added, added.perform(TITHE_SPELL))
        assertEquals(false, added.perform(OPEN_HAND).handCollapsed)
    }

    @Test
    fun counterControlFollowsManaTitheAndOnlyActsOnTheTopSpell() {
        val cast = hand.dispatch(GameAction.MoveCard(TITHE, GameZone.STACK))
        assertEquals(listOf(SHOCK, TITHE), cast.board.stackCards().map { it.instanceId })
        assertSame(cast, cast.perform(SALVE_SPELL))
        assertSame(cast, cast.dispatch(GameAction.MoveCard(TITHE, GameZone.GRAVEYARD)))
        val paid = cast.dispatch(GameAction.UpdateManaPool(PLAYER, "W", -1))
        assertEquals(0, paid.board.playerById(PLAYER)!!.manaPool.getOrDefault("W", 0))
        assertSame(paid, paid.dispatch(GameAction.MoveCard(SHOCK, GameZone.GRAVEYARD)))
        val resolved = paid.dispatch(GameAction.MoveCard(TITHE, GameZone.GRAVEYARD))
        assertEquals(PracticeStep.COUNTER_SHOCK, resolved.step)
        assertSame(resolved, resolved.perform(RESOLVE))
        val done = resolved.dispatch(GameAction.MoveCard(SHOCK, GameZone.GRAVEYARD))
        assertTrue(done.board.stackCards().isEmpty())
        assertEquals(null, done.step)
    }

    @Test
    fun resolvingBothSpellsLeavesLifeChangesToThePlayer() {
        val resolved = hand.perform(SALVE_SPELL).perform(PAY).perform(RESOLVE)
        assertEquals(PracticeStep.RESOLVE_SHOCK, resolved.step)
        assertSame(resolved, resolved.perform(COUNTER))
        val done = resolved.perform(RESOLVE)
        assertTrue(done.board.stackCards().isEmpty())
        assertEquals(20, done.board.playerById(PLAYER)!!.life)
        assertEquals(null, done.step)
    }

    @Test
    fun lifeTopicOnlyEditsTheIntendedSeatAndAmount() {
        val start = PracticeRound(practiceCards, PracticeTopic.LIFE)
        assertSame(start, start.dispatch(GameAction.UpdateLife(PLAYER, 5)))
        assertSame(start, start.dispatch(GameAction.UpdateLife(OPPONENT, 1)))
        val gain = start.dispatch(GameAction.UpdateLife(PLAYER, 1))
        assertEquals(21, gain.board.playerById(PLAYER)!!.life)
        val lower = gain.dispatch(GameAction.UpdateLife(PLAYER, -1))
        assertEquals(20, lower.board.playerById(PLAYER)!!.life)
        val done = lower.dispatch(GameAction.UpdateLife(OPPONENT, -1))
        assertEquals(19, done.board.playerById(OPPONENT)!!.life)
        assertEquals(null, done.step)
    }
}
