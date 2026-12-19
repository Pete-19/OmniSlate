package com.omnislate.app

import com.omnislate.app.game.model.GameAction
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.TurnPhase
import com.omnislate.app.ui.practice.PLAINS
import com.omnislate.app.ui.practice.PracticeMove
import com.omnislate.app.ui.practice.PracticeMove.*
import com.omnislate.app.ui.practice.PracticeRound
import com.omnislate.app.ui.practice.PracticeTopic
import com.omnislate.app.ui.practice.PracticeStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PracticeRoundTest {
    @Test
    fun correctMovesChangeTheBoardAndUndoRestoresThePreviousPosition() {
        val start = PracticeRound(practiceCards, PracticeTopic.CARDS)
        assertEquals(GameZone.LIBRARY, start.board.cards.single().zone)
        val hand = start.dispatch(GameAction.DrawCard(PracticeRound.PLAYER))
        assertEquals(GameZone.HAND, hand.board.cards.single().zone)
        val field = hand.dispatch(GameAction.MoveCard(PLAINS, GameZone.BATTLEFIELD))
        assertEquals(GameZone.BATTLEFIELD, field.board.cards.single().zone)
        val tapped = field.dispatch(GameAction.TapCard(PLAINS))
        assertTrue(tapped.board.cards.single().isTapped)
        val restored = tapped.perform(UNDO)
        assertEquals(PracticeStep.PASS, restored.step)
        assertEquals(field.board, restored.board)
        val passed = restored.dispatch(GameAction.AdvancePhase(passTurn = true))
        assertEquals(null, passed.step)
        assertNotEquals(PracticeRound.PLAYER, passed.board.activePlayerId)
        assertEquals(2, passed.board.turnNumber)
        assertEquals(TurnPhase.UNTAP, passed.board.currentPhase)
        assertSame(passed, passed.perform(PASS))
        assertEquals(PracticeStep.DRAW, PracticeRound(practiceCards, PracticeTopic.CARDS).step)
    }

    @Test
    fun wrongTargetsAndRepeatedInputsCannotChangeTheExercise() {
        val start = PracticeRound(practiceCards, PracticeTopic.CARDS)
        assertSame(start, start.perform(UNDO))
        assertSame(start, start.dispatch(GameAction.DrawCard("guide")))
        assertSame(start, start.dispatch(GameAction.UpdateLife(PracticeRound.PLAYER, -1)))
        val hand = start.perform(DRAW)
        assertSame(hand, hand.dispatch(GameAction.DrawCard(PracticeRound.PLAYER)))
        assertSame(hand, hand.dispatch(GameAction.MoveCard("other", GameZone.BATTLEFIELD)))
        assertSame(hand, hand.dispatch(GameAction.MoveCard(PLAINS, GameZone.STACK)))
        assertSame(hand, hand.dispatch(GameAction.MoveCard(PLAINS, GameZone.BATTLEFIELD, enterTapped = true)))
        val field = hand.perform(PLAY)
        assertSame(field, field.dispatch(GameAction.TapCard("other")))
        val tapped = field.perform(LAND)
        assertSame(tapped, tapped.dispatch(GameAction.TapCard(PLAINS)))
        val restored = tapped.perform(UNDO)
        assertSame(restored, restored.perform(UNDO))
        assertSame(restored, restored.dispatch(GameAction.AdvancePhase(passTurn = false)))
    }

    @Test
    fun everyRestoredCheckpointCanFinishUsingOneTapControls() {
        val visited = mutableSetOf<PracticeStep>()
        fun checkRound(round: PracticeRound) {
            val restored = PracticeRound.restore(practiceCards, round.topic, round.moves)
            assertFalse(restored.board.isMultiplayerMatch)
            assertEquals(round.step, restored.step)
            assertEquals(round.board.cards, restored.board.cards)
            assertEquals(round.board.players, restored.board.players)
            assertEquals(round.board.currentPhase, restored.board.currentPhase)
            assertEquals(round.board.arrows, restored.board.arrows)
            assertEquals(round.handCollapsed, restored.handCollapsed)
            val step = restored.step
            if (step == null) {
                assertEquals(round.topic.steps.size, round.moves.size)
                return
            }
            visited += step
            for (move in PracticeMove.entries) {
                if (move in step.choices) checkRound(restored.perform(move))
                else assertSame(restored, restored.perform(move))
            }
        }
        for (topic in PracticeTopic.entries) checkRound(PracticeRound(practiceCards, topic))
        assertEquals(PracticeStep.entries.toSet(), visited)
    }
}
