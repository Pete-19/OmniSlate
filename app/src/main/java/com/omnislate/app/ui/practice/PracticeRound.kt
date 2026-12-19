package com.omnislate.app.ui.practice

import com.omnislate.app.game.model.GameAction
import com.omnislate.app.game.model.GameReducer
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.MatchState
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.game.model.TurnPhase
import com.omnislate.app.ui.practice.PracticeMove.*
import com.omnislate.app.ui.practice.PracticeRound.Companion.OPPONENT
import com.omnislate.app.ui.practice.PracticeRound.Companion.PLAYER

/** Each topic opens directly on the part of the tabletop it demonstrates. */
internal enum class PracticeTopic(val title: String, val summary: String, vararg steps: PracticeStep) {
    CARDS("Card gestures", "Draw, play, tap, undo and pass",
        PracticeStep.DRAW, PracticeStep.PLAY, PracticeStep.TAP, PracticeStep.UNDO, PracticeStep.PASS),
    TARGETS("Phases & targeting", "Change phases, draw and clear arrows",
        PracticeStep.ATTACK, PracticeStep.TAP_GRIFFIN, PracticeStep.AIM, PracticeStep.CLEAR, PracticeStep.DAMAGE),
    STACK("Mana & stack", "Track mana, cast and use the stack controls",
        PracticeStep.TAP, PracticeStep.ADD, PracticeStep.HAND, PracticeStep.CAST,
        PracticeStep.PAY, PracticeStep.RESOLVE, PracticeStep.RESOLVE_SHOCK),
    LIFE("Life totals", "Adjust your life and other seats in solo play",
        PracticeStep.PLUS, PracticeStep.MINUS, PracticeStep.SEAT);

    val steps = steps.toList()
}

internal enum class PracticeMove(val label: String) {
    DRAW("Draw one"), PLAY("Play card"), LAND("Tap Plains"), UNDO("Undo tap"), PASS("Pass turn"),
    ATTACK("Choose attackers"), GRIFFIN_TAP("Tap Wild Griffin"), AIM("Target opponent"), CLEAR("Clear arrows"), DAMAGE("Combat damage"),
    WHITE("Add white mana"), OPEN_HAND("Expand hand"), TITHE_SPELL("Cast Mana Tithe"), SALVE_SPELL("Cast Healing Salve"),
    PAY("Spend white mana"), RESOLVE("Resolve top spell"), COUNTER("Counter top spell"),
    HEAL("Gain one life"), HURT("Lose one life"), HIT("Lower opponent life")
}

internal enum class PracticeStep(val title: String, val instruction: String, vararg moves: PracticeMove) {
    DRAW("Draw a card", "Double-tap Library on the right.", PracticeMove.DRAW),
    PLAY("Play a land", "Swipe Plains up from your hand. Hold the card to read its Oracle text.", PracticeMove.PLAY),
    TAP("Tap a permanent", "Tap Plains once. Tap again in a match to untap it.", LAND),
    UNDO("Undo the last action", "Tap the curved arrow at the top right.", PracticeMove.UNDO),
    PASS("Pass the turn", "Tap PASS at the bottom of the phase rail.", PracticeMove.PASS),
    ATTACK("Change phases", "Tap ATK on the left rail to jump to Declare Attackers.", PracticeMove.ATTACK),
    TAP_GRIFFIN("Tap a creature", "Tap Wild Griffin on the battlefield.", GRIFFIN_TAP),
    AIM("Draw a targeting arrow", "Drag from Wild Griffin to the opponent’s life total. Release on the heart.", PracticeMove.AIM),
    CLEAR("Clear targeting arrows", "Tap Clear on the center divider to remove all arrows.", PracticeMove.CLEAR),
    DAMAGE("Jump to damage", "Tap DMG on the left rail. Adjust life totals separately.", PracticeMove.DAMAGE),
    ADD("Add mana", "Tap the white sun in Mana Pool. Tapping a land leaves the pool unchanged.", WHITE),
    HAND("Expand your hand", "Tap Hand at the bottom. The chevron folds it away again.", OPEN_HAND),
    CAST("Cast an instant", "Swipe either card up to put it on the stack above Shock.", TITHE_SPELL, SALVE_SPELL),
    PAY("Spend mana", "Tap the minus below the white sun to remove one mana.", PracticeMove.PAY),
    RESOLVE("Resolve the top spell", "Tap Resolve in the stack panel. Apply any life or counter changes manually.", PracticeMove.RESOLVE),
    RESOLVE_SHOCK("Clear the stack", "Tap Resolve on Shock. In multiplayer, each player manages their own spells.", PracticeMove.RESOLVE),
    COUNTER_SHOCK("Mark a spell as countered", "Tap Counter (GY) on Shock. In multiplayer, the spell’s controller taps this button.", COUNTER),
    PLUS("Increase your life", "Tap +1 beside your life total on the right. Use +5 for larger changes.", HEAL),
    MINUS("Decrease your life", "Tap −1 beside your life total. The −5 button works the same way.", HURT),
    SEAT("Edit another seat", "Tap − next to the opponent’s heart. In multiplayer each player edits their own life.", HIT);

    val choices = moves.toList()
}

private fun practiceBoard(cards: PracticeCards, topic: PracticeTopic): MatchState {
    val setup = when (topic) {
        PracticeTopic.CARDS -> listOf(cards.card(PLAINS, PLAYER, GameZone.LIBRARY))
        PracticeTopic.TARGETS -> listOf(cards.card(GRIFFIN, PLAYER, GameZone.BATTLEFIELD))
        PracticeTopic.STACK -> listOf(
            cards.card(PLAINS, PLAYER, GameZone.BATTLEFIELD),
            cards.card(TITHE, PLAYER, GameZone.HAND),
            cards.card(SALVE, PLAYER, GameZone.HAND),
            cards.card(MOUNTAIN, OPPONENT, GameZone.BATTLEFIELD).copy(isTapped = true),
            cards.card(SHOCK, OPPONENT, GameZone.STACK)
        )
        PracticeTopic.LIFE -> emptyList()
    }
    return MatchState(
        matchId = "practice-${topic.name}",
        players = listOf(PlayerState(PLAYER, "You", life = 20), PlayerState(OPPONENT, "Opponent", life = 20, seatColorIndex = 1)),
        activePlayerId = PLAYER,
        cards = setup
    )
}

/** Local practice uses the tabletop reducer without creating a session or writing a match save. */
internal class PracticeRound private constructor(
    val topic: PracticeTopic,
    val board: MatchState,
    val moves: List<PracticeMove>,
    private val beforeTap: MatchState? = null
) {
    constructor(cards: PracticeCards, topic: PracticeTopic) : this(topic, practiceBoard(cards, topic), emptyList())

    val step: PracticeStep? get() = when (val current = topic.steps.getOrNull(moves.size)) {
        PracticeStep.RESOLVE_SHOCK -> if (TITHE_SPELL in moves) PracticeStep.COUNTER_SHOCK else current
        else -> current
    }
    val handCollapsed get() = topic == PracticeTopic.STACK && OPEN_HAND !in moves

    fun dispatch(action: GameAction): PracticeRound {
        val move = when (action) {
            is GameAction.DrawCard -> if (action.playerId == PLAYER && action.count == 1) DRAW else null
            is GameAction.TapCard -> when {
                action.tapped == false -> null
                action.instanceId == PLAINS -> LAND
                action.instanceId == GRIFFIN -> GRIFFIN_TAP
                else -> null
            }
            is GameAction.AdvancePhase -> when {
                action.passTurn -> PASS
                action.targetPhase == TurnPhase.ATTACKERS -> ATTACK
                action.targetPhase == TurnPhase.DAMAGE -> DAMAGE
                else -> null
            }
            is GameAction.AddArrow -> if (action.sourceCardId == GRIFFIN && action.targetId == "PLAYER_$OPPONENT") AIM else null
            is GameAction.ClearAllArrows -> CLEAR
            is GameAction.UpdateManaPool -> when {
                action.playerId != PLAYER || action.symbol != "W" -> null
                action.delta == 1 -> WHITE
                action.delta == -1 -> PAY
                else -> null
            }
            is GameAction.UpdateLife -> when {
                action.playerId == OPPONENT && action.delta == -1 -> HIT
                action.playerId == PLAYER && action.delta == 1 -> HEAL
                action.playerId == PLAYER && action.delta == -1 -> HURT
                else -> null
            }
            is GameAction.MoveCard -> when {
                action.enterTapped || action.isFaceDown || action.newControllerId != null -> null
                action.instanceId == PLAINS && action.targetZone == GameZone.BATTLEFIELD -> PLAY
                action.instanceId == TITHE && action.targetZone == GameZone.STACK -> TITHE_SPELL
                action.instanceId == SALVE && action.targetZone == GameZone.STACK -> SALVE_SPELL
                action.targetZone != GameZone.GRAVEYARD || board.stackCards().lastOrNull()?.instanceId != action.instanceId -> null
                step == PracticeStep.COUNTER_SHOCK -> COUNTER
                else -> RESOLVE
            }
            else -> null
        }
        return if (move == null) this else perform(move)
    }

    // The same set of permitted actions drives touch, accessibility and checkpoint replay.
    fun perform(move: PracticeMove): PracticeRound {
        if (step?.choices?.contains(move) != true) return this
        val action = when (move) {
            DRAW -> GameAction.DrawCard(PLAYER)
            PLAY -> GameAction.MoveCard(PLAINS, GameZone.BATTLEFIELD)
            LAND -> GameAction.TapCard(PLAINS)
            UNDO, OPEN_HAND -> null
            PASS -> GameAction.AdvancePhase(passTurn = true)
            ATTACK -> GameAction.AdvancePhase(targetPhase = TurnPhase.ATTACKERS)
            GRIFFIN_TAP -> GameAction.TapCard(GRIFFIN)
            AIM -> GameAction.AddArrow("practice-arrow", GRIFFIN, "PLAYER_$OPPONENT")
            CLEAR -> GameAction.ClearAllArrows()
            DAMAGE -> GameAction.AdvancePhase(targetPhase = TurnPhase.DAMAGE)
            WHITE -> GameAction.UpdateManaPool(PLAYER, "W", 1)
            TITHE_SPELL -> GameAction.MoveCard(TITHE, GameZone.STACK)
            SALVE_SPELL -> GameAction.MoveCard(SALVE, GameZone.STACK)
            PAY -> GameAction.UpdateManaPool(PLAYER, "W", -1)
            RESOLVE, COUNTER -> GameAction.MoveCard(board.stackCards().last().instanceId, GameZone.GRAVEYARD)
            HEAL -> GameAction.UpdateLife(PLAYER, 1)
            HURT -> GameAction.UpdateLife(PLAYER, -1)
            HIT -> GameAction.UpdateLife(OPPONENT, -1)
        }
        val next = when {
            move == UNDO -> checkNotNull(beforeTap)
            action == null -> board
            else -> GameReducer.reduce(board, action)
        }
        return PracticeRound(topic, next, moves + move, if (move == LAND) board else null)
    }

    companion object {
        const val PLAYER = "practice-player"
        const val OPPONENT = "practice-opponent"

        fun restore(cards: PracticeCards, topic: PracticeTopic, moves: List<PracticeMove>) =
            moves.fold(PracticeRound(cards, topic)) { round, move -> round.perform(move) }
    }
}
