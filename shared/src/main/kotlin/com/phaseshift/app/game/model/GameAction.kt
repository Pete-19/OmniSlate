package com.phaseshift.app.game.model

import kotlinx.serialization.Serializable

@Serializable
sealed interface GameAction {
    val timestamp: Long

    @Serializable
    data class StartMatch(
        val matchId: String,
        val players: List<PlayerState>,
        val initialCards: List<CardInstance>,
        val startingHandSize: Int = 7,
        val randomSeed: Long = 1337L,
        val isMultiplayerMatch: Boolean = false,
        val startingPlayerId: String? = null,
        val allowUndo: Boolean = true,
        val allowUndoDuringOtherTurns: Boolean = true,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class DrawCard(
        val playerId: String,
        val count: Int = 1,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class Mulligan(
        val playerId: String,
        val handSize: Int = 7,
        val randomSeed: Long = System.currentTimeMillis(),
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class MoveCard(
        val instanceId: String,
        val targetZone: GameZone,
        val newControllerId: String? = null,
        val targetRow: BattlefieldRow? = null,
        val enterTapped: Boolean = false,
        val xPercent: Float? = null,
        val yPercent: Float? = null,
        val toBottomOfLibrary: Boolean = false,
        val isFaceDown: Boolean = false,
        val libraryOffsetFromTop: Int? = null,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class MoveCardAndShuffle(
        val cardId: String,
        val targetZone: GameZone,
        val enterTapped: Boolean = false,
        val randomSeed: Long = System.currentTimeMillis(),
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class TapCard(
        val instanceId: String,
        val tapped: Boolean? = null,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class UntapAll(
        val playerId: String,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class TransformCard(
        val instanceId: String,
        val toggleFaceDown: Boolean = false,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class ModifyCounter(
        val instanceId: String,
        val counterType: String,
        val delta: Int,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class SpawnToken(
        val instanceId: String,
        val controllerId: String,
        val name: String,
        val manaCost: String? = null,
        val typeLine: String = "Token Creature",
        val oracleText: String? = null,
        val power: String? = "1",
        val toughness: String? = "1",
        val imageUri: String? = null,
        val oracleId: String = "token",
        val enterTapped: Boolean = false,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class CloneCard(
        val sourceCardId: String,
        val newInstanceId: String,
        val controllerId: String? = null,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class AttachCard(
        val sourceCardId: String,
        val targetCardId: String? = null,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class UpdateCardMetadata(
        val instanceId: String,
        val powerModDelta: Int = 0,
        val toughnessModDelta: Int = 0,
        val resetTempPt: Boolean = false,
        val toggleDoesNotUntap: Boolean = false,
        val setAnnotation: String? = null,
        val updateAnnotation: Boolean = false,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class UpdateLife(
        val playerId: String,
        val delta: Int,
        val poisonDelta: Int = 0,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class UpdateCommanderDamage(
        val playerId: String,
        val commanderName: String,
        val delta: Int,
        val alsoAdjustLife: Boolean = true,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class UpdateManaPool(
        val playerId: String,
        val symbol: String = "C",
        val delta: Int = 0,
        val clearAll: Boolean = false,
        val toggleLock: Boolean = false,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class UpdatePlayerCounters(
        val playerId: String,
        val energyDelta: Int = 0,
        val experienceDelta: Int = 0,
        val commanderCastDelta: Int = 0,
        val commanderCastKey: String? = null,
        val stormDelta: Int = 0,
        val toggleRevealTopOfLibrary: Boolean = false,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class AdvancePhase(
        val passTurn: Boolean = false,
        val targetPhase: TurnPhase? = null,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class SetActiveStartingPlayer(
        val targetPlayerId: String,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class ShuffleLibrary(
        val playerId: String,
        val randomSeed: Long = System.currentTimeMillis(),
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class ScryMillTop(
        val playerId: String,
        val millCount: Int = 0,
        val putOnBottomInstanceIds: List<String> = emptyList(),
        val keepOnTopInstanceIds: List<String> = emptyList(),
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class ExileTopCards(
        val playerId: String,
        val count: Int = 1,
        val isFaceDown: Boolean = false,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class DiscardRandom(
        val playerId: String,
        val count: Int = 1,
        val randomSeed: Long = System.currentTimeMillis(),
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class RevealCards(
        val playerId: String,
        val cardInstanceIds: List<String>,
        val title: String = "Revealed Cards",
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class DismissReveal(
        val playerId: String,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class SendPriorityAlert(
        val playerId: String,
        val message: String = "Holds priority / In response!",
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class DismissPriorityAlert(
        val alertId: String? = null,
        val senderPlayerId: String? = null,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class RequestCardControl(
        val requesterId: String,
        val cardId: String,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class RespondControlRequest(
        val responderId: String,
        val accept: Boolean,
        val requestId: String? = null,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class ConcedePlayer(
        val playerId: String,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class SetPlayerAbsentExempt(
        val playerId: String,
        val exempt: Boolean,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class LogEffect(
        val playerId: String,
        val effectMessage: String,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class AddArrow(
        val arrowId: String,
        val sourceCardId: String,
        val targetId: String,
        val colorHex: Long = 0xFFEF4444,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class RemoveArrowsFromCard(
        val cardId: String,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class ClearAllArrows(
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class RollDie(
        val playerId: String,
        val sides: Int = 20,
        val result: Int,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction

    @Serializable
    data class JoinSeat(
        val playerId: String,
        val playerName: String,
        val deckCards: List<CardInstance> = emptyList(),
        val startingLife: Int = 40,
        val startingHandSize: Int = 7,
        val replaceDeckIfFreshSeat: Boolean = true,
        val randomSeed: Long = System.currentTimeMillis(),
        val friendCode: String? = null,
        override val timestamp: Long = System.currentTimeMillis()
    ) : GameAction
}
