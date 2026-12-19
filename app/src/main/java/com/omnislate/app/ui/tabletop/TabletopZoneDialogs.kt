package com.omnislate.app.ui.tabletop

import androidx.compose.runtime.Composable
import com.omnislate.app.game.model.GameAction
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.MatchState
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.ui.theme.ArenaGold

@Composable
internal fun TabletopZoneDialogs(
    overlays: TabletopOverlayState,
    matchState: MatchState,
    localPlayer: PlayerState,
    isMultiplayer: Boolean,
    onDispatchAction: (GameAction) -> Unit
) {
    overlays.scryPromptPlayerId?.let { targetPlayerId ->
        val libCards = matchState.cardsInZone(targetPlayerId, GameZone.LIBRARY)
        ScryCountPromptDialog(
            librarySize = libCards.size,
            onConfirmCount = { chosenX ->
                overlays.scryPromptPlayerId = null
                val actualCards = libCards.take(chosenX)
                if (actualCards.isNotEmpty()) {
                    onDispatchAction(
                        GameAction.LogEffect(
                            playerId = targetPlayerId,
                            effectMessage = "Looking at top ${actualCards.size} card${if (actualCards.size == 1) "" else "s"} of Library"
                        )
                    )
                    overlays.activeScrySession = Triple(
                        targetPlayerId,
                        actualCards.size,
                        actualCards.map { it.instanceId }
                    )
                }
            },
            onDismiss = { overlays.scryPromptPlayerId = null }
        )
    }

    overlays.activeScrySession?.let { (scryPlayerId, initialChosenCount, lockedIds) ->
        val currentLibrary = matchState.cardsInZone(scryPlayerId, GameZone.LIBRARY)
        val lockedSet = lockedIds.toSet()
        val scryPool = currentLibrary.filter { it.instanceId in lockedSet }

        VisualScrySurveilModal(
            scryCards = scryPool,
            totalLibrarySize = currentLibrary.size,
            initialChosenCount = initialChosenCount,
            onKeepOnTop = { card ->
                onDispatchAction(
                    GameAction.ScryMillTop(
                        playerId = scryPlayerId,
                        keepOnTopInstanceIds = listOf(card.instanceId)
                    )
                )
            },
            onPutOnBottom = { card ->
                onDispatchAction(
                    GameAction.ScryMillTop(
                        playerId = scryPlayerId,
                        putOnBottomInstanceIds = listOf(card.instanceId)
                    )
                )
                val remaining = lockedIds.filterNot { it == card.instanceId }
                overlays.activeScrySession = if (remaining.isEmpty()) null else Triple(scryPlayerId, initialChosenCount, remaining)
            },
            onMoveCard = { card, targetZone, isFaceDown ->
                onDispatchAction(
                    GameAction.MoveCard(
                        instanceId = card.instanceId,
                        targetZone = targetZone,
                        isFaceDown = isFaceDown
                    )
                )
                val remaining = lockedIds.filterNot { it == card.instanceId }
                overlays.activeScrySession = if (remaining.isEmpty()) null else Triple(scryPlayerId, initialChosenCount, remaining)
            },
            onInspectCard = { card ->
                overlays.readCardTarget = card
            },
            onDismiss = { overlays.activeScrySession = null }
        )
    }

    overlays.showDrawMillModalForPlayerId?.let { targetPlayerId ->
        LibraryBatchActionModal(
            onDrawCount = { count ->
                onDispatchAction(GameAction.DrawCard(targetPlayerId, count))
                overlays.showDrawMillModalForPlayerId = null
            },
            onMillCount = { count ->
                onDispatchAction(GameAction.ScryMillTop(targetPlayerId, millCount = count))
                overlays.showDrawMillModalForPlayerId = null
            },
            onExileTopCount = { count, isFaceDown ->
                onDispatchAction(GameAction.ExileTopCards(targetPlayerId, count = count, isFaceDown = isFaceDown))
                overlays.showDrawMillModalForPlayerId = null
            },
            onRevealTopCount = { count ->
                val topCards = matchState.cardsInZone(targetPlayerId, GameZone.LIBRARY).take(count)
                if (topCards.isNotEmpty()) {
                    val topIds = topCards.map { it.instanceId }
                    onDispatchAction(
                        GameAction.RevealCards(
                            playerId = targetPlayerId,
                            cardInstanceIds = topIds,
                            title = "Revealed Top ${topCards.size} of Library"
                        )
                    )
                }
                overlays.showDrawMillModalForPlayerId = null
            },
            onMulliganTo = { handSize ->
                overlays.showDrawMillModalForPlayerId = null
                overlays.pendingConfirm = PendingConfirmation(
                    title = "Mulligan to $handSize?",
                    message = "Shuffle your hand back into your Library and draw $handSize new card(s)?",
                    confirmLabel = "Mulligan to $handSize",
                    confirmColor = ArenaGold,
                    onConfirm = {
                        onDispatchAction(GameAction.Mulligan(targetPlayerId, handSize = handSize))
                    }
                )
            },
            onDismiss = { overlays.showDrawMillModalForPlayerId = null }
        )
    }

    overlays.showCountersModalForPlayerId?.let { pid ->
        TabletopCountersModalHost(
            matchState = matchState,
            targetPlayerId = pid,
            localPlayer = localPlayer,
            isMultiplayer = isMultiplayer,
            onDispatchAction = onDispatchAction,
            onDismiss = { overlays.showCountersModalForPlayerId = null }
        )
    }
}
