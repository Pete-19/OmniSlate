package com.omnislate.app.ui.tabletop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameAction
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.MatchState
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.ui.seatAccentColor

@Composable
internal fun TabletopCountersModalHost(
    matchState: MatchState,
    targetPlayerId: String,
    localPlayer: PlayerState,
    isMultiplayer: Boolean,
    onDispatchAction: (GameAction) -> Unit,
    onDismiss: () -> Unit
) {
    val refreshed = matchState.playerById(targetPlayerId) ?: localPlayer
    val readOnlyCounters = isMultiplayer && refreshed.playerId != localPlayer.playerId
    val commandersByOwnerId = remember(matchState.cards) {
        matchState.cards
            .filter { !it.isToken && (it.isCommander || it.zone == GameZone.COMMAND) }
            .groupBy { it.ownerId }
            .mapValues { (_, list) -> list.map { it.name }.distinct() }
    }
    val playerCommanders = commandersByOwnerId[refreshed.playerId].orEmpty()
    val commanderDamageSources = remember(matchState.players, commandersByOwnerId, localPlayer.playerId) {
        matchState.players.flatMap { seat ->
            val seatDisplay = if (seat.playerId == localPlayer.playerId) {
                "${seat.name} (You)"
            } else {
                seat.name
            }
            val accent = seatAccentColor(seat.seatColorIndex)
            val seatCommanders = commandersByOwnerId[seat.playerId].orEmpty()
            if (seatCommanders.size >= 2) {
                seatCommanders.map { cmdName ->
                    CommanderDamageSourceEntry(
                        damageKey = "${seat.playerId}::$cmdName",
                        displayLabel = cmdName,
                        subtitle = "From $seatDisplay (Partner Commander)",
                        accent = accent,
                        legacyKey = null
                    )
                }
            } else {
                val singleCmd = seatCommanders.firstOrNull()
                listOf(
                    CommanderDamageSourceEntry(
                        damageKey = seat.playerId,
                        displayLabel = if (singleCmd != null) "$seatDisplay — $singleCmd" else seatDisplay,
                        subtitle = "Combat damage from ${seatDisplay}'s commander",
                        accent = accent,
                        legacyKey = seat.name
                    )
                )
            }
        }
    }
    PlayerCountersAndCommanderModal(
        player = refreshed,
        playerCommanders = playerCommanders,
        commanderDamageSources = commanderDamageSources,
        readOnly = readOnlyCounters,
        onPoisonDelta = { delta ->
            onDispatchAction(GameAction.UpdateLife(playerId = refreshed.playerId, delta = 0, poisonDelta = delta))
        },
        onEnergyDelta = { delta ->
            onDispatchAction(GameAction.UpdatePlayerCounters(playerId = refreshed.playerId, energyDelta = delta))
        },
        onExperienceDelta = { delta ->
            onDispatchAction(GameAction.UpdatePlayerCounters(playerId = refreshed.playerId, experienceDelta = delta))
        },
        onCommanderCastDelta = { cmdKey, delta ->
            onDispatchAction(
                GameAction.UpdatePlayerCounters(
                    playerId = refreshed.playerId,
                    commanderCastDelta = delta,
                    commanderCastKey = cmdKey
                )
            )
        },
        onStormDelta = { delta ->
            onDispatchAction(GameAction.UpdatePlayerCounters(playerId = refreshed.playerId, stormDelta = delta))
        },
        onCommanderDamageDelta = { cmdSeatKey, delta ->
            onDispatchAction(
                GameAction.UpdateCommanderDamage(
                    playerId = refreshed.playerId,
                    commanderName = cmdSeatKey,
                    delta = delta,
                    alsoAdjustLife = true
                )
            )
        },
        onDismiss = onDismiss
    )
}

@Composable
internal fun TabletopRevealShowcaseHost(
    matchState: MatchState,
    localPlayerId: String,
    isMultiplayer: Boolean,
    onInspectPreview: (CardInstance) -> Unit,
    onDispatchAction: (GameAction) -> Unit
) {
    val revealEvent = matchState.activeReveal
        ?.takeIf { localPlayerId !in it.dismissedByPlayerIds }
        ?: return
    val canControlRevealed = !isMultiplayer || revealEvent.revealerPlayerId == localPlayerId
    RevealedCardsShowcaseModal(
        revealEvent = revealEvent,
        onInspectCard = { cardRef -> onInspectPreview(cardRef.toPreviewCardInstance()) },
        canControlCards = canControlRevealed,
        onKeepOnTop = { ref ->
            val currentZone = matchState.cards.firstOrNull { it.instanceId == ref.instanceId }?.zone
            if (currentZone == GameZone.LIBRARY) {
                onDispatchAction(
                    GameAction.ScryMillTop(
                        playerId = revealEvent.revealerPlayerId,
                        keepOnTopInstanceIds = listOf(ref.instanceId)
                    )
                )
            } else {
                onDispatchAction(
                    GameAction.MoveCard(
                        instanceId = ref.instanceId,
                        targetZone = GameZone.LIBRARY,
                        toBottomOfLibrary = false
                    )
                )
            }
        },
        onPutOnBottom = { ref ->
            val currentZone = matchState.cards.firstOrNull { it.instanceId == ref.instanceId }?.zone
            if (currentZone == GameZone.LIBRARY) {
                onDispatchAction(
                    GameAction.ScryMillTop(
                        playerId = revealEvent.revealerPlayerId,
                        putOnBottomInstanceIds = listOf(ref.instanceId)
                    )
                )
            } else {
                onDispatchAction(
                    GameAction.MoveCard(
                        instanceId = ref.instanceId,
                        targetZone = GameZone.LIBRARY,
                        toBottomOfLibrary = true
                    )
                )
            }
        },
        onMoveCard = { ref, targetZone, isFaceDown ->
            onDispatchAction(
                GameAction.MoveCard(
                    instanceId = ref.instanceId,
                    targetZone = targetZone,
                    isFaceDown = isFaceDown
                )
            )
        },
        onSendAllToTop = { remainingRefs ->
            val libIds = remainingRefs.map { it.instanceId }.filter { id ->
                matchState.cards.firstOrNull { it.instanceId == id }?.zone == GameZone.LIBRARY
            }
            val nonLibIds = remainingRefs.map { it.instanceId }.filter { it !in libIds }
            if (libIds.isNotEmpty()) {
                onDispatchAction(
                    GameAction.ScryMillTop(
                        playerId = revealEvent.revealerPlayerId,
                        keepOnTopInstanceIds = libIds
                    )
                )
            }
            nonLibIds.forEach { id ->
                onDispatchAction(
                    GameAction.MoveCard(
                        instanceId = id,
                        targetZone = GameZone.LIBRARY,
                        toBottomOfLibrary = false
                    )
                )
            }
        },
        onSendAllToBottom = { remainingRefs ->
            val libIds = remainingRefs.map { it.instanceId }.filter { id ->
                matchState.cards.firstOrNull { it.instanceId == id }?.zone == GameZone.LIBRARY
            }
            val nonLibIds = remainingRefs.map { it.instanceId }.filter { it !in libIds }
            if (libIds.isNotEmpty()) {
                onDispatchAction(
                    GameAction.ScryMillTop(
                        playerId = revealEvent.revealerPlayerId,
                        putOnBottomInstanceIds = libIds
                    )
                )
            }
            nonLibIds.forEach { id ->
                onDispatchAction(
                    GameAction.MoveCard(
                        instanceId = id,
                        targetZone = GameZone.LIBRARY,
                        toBottomOfLibrary = true
                    )
                )
            }
        },
        onDismiss = {
            onDispatchAction(GameAction.DismissReveal(playerId = localPlayerId))
        }
    )
}
