package com.omnislate.app.ui.tabletop

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import com.omnislate.app.game.model.BattlefieldRow
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameAction
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.MatchState
import com.omnislate.app.game.model.PlayerState
import java.util.UUID

@Composable
internal fun BoxScope.TabletopInspector(
    overlays: TabletopOverlayState,
    handSpread: HandSpreadState,
    matchState: MatchState,
    inspectedCard: CardInstance?,
    localPlayer: PlayerState,
    isMultiplayer: Boolean,
    arrowCardIds: Set<String>,
    siblingCardsForField: (CardInstance) -> List<CardInstance>,
    onDispatchAction: (GameAction) -> Unit,
    onSpawnLinkedToken: (CardInstance) -> Unit
) {
    // Slide-over Cockatrice Card Inspector Sheet
    if (inspectedCard != null) {
        val hostName = inspectedCard.attachedToCardId?.let { hostId ->
            matchState.cards.firstOrNull { it.instanceId == hostId }
                ?.takeIf { it.canViewerSeeIdentity(localPlayer.playerId, isMultiplayer) }
                ?.name
        }
        val ownerSeat = matchState.playerById(inspectedCard.controllerId)
        val isTopOfOwnerLib = inspectedCard.zone == GameZone.LIBRARY &&
            matchState.cardsInZone(inspectedCard.controllerId, GameZone.LIBRARY).firstOrNull()?.instanceId == inspectedCard.instanceId
        val inspectorSiblings = siblingCardsForField(inspectedCard)

        CardInspectorSheet(
            card = inspectedCard,
            siblingCards = inspectorSiblings,
            onSelectCard = { nextCard ->
                overlays.inspectedCardId = nextCard.instanceId
            },
            players = matchState.players,
            viewerPlayerId = localPlayer.playerId,
            isMultiplayer = isMultiplayer,
            ownerRevealsTopCard = ownerSeat?.revealTopOfLibrary == true,
            isTopOfLibrary = isTopOfOwnerLib,
            hasAttachedArrows = inspectedCard.instanceId in arrowCardIds,
            attachedHostName = hostName,
            alignment = if (overlays.inspectSide == InspectSide.LEFT) Alignment.CenterStart else Alignment.CenterEnd,
            onDismiss = {
                overlays.inspectedCardId = null
                if (handSpread.reopenSpreadHandOnInspectorDismiss) {
                    handSpread.reopenSpreadHandOnInspectorDismiss = false
                    overlays.showSpreadHandModal = true
                }
            },
            onReadCard = { overlays.readCardTarget = inspectedCard },
            onToggleTap = {
                handSpread.reopenSpreadHandOnInspectorDismiss = false
                onDispatchAction(GameAction.TapCard(inspectedCard.instanceId))
            },
            onStartTargetingFromCard = {
                handSpread.reopenSpreadHandOnInspectorDismiss = false
                overlays.pendingAttachSourceCard = null
                overlays.pendingTargetSourceCard = inspectedCard
                overlays.inspectedCardId = null
            },
            onRemoveArrowsFromCard = {
                handSpread.reopenSpreadHandOnInspectorDismiss = false
                onDispatchAction(GameAction.RemoveArrowsFromCard(inspectedCard.instanceId))
            },
            onStartAttachFromCard = {
                handSpread.reopenSpreadHandOnInspectorDismiss = false
                overlays.pendingTargetSourceCard = null
                overlays.pendingAttachSourceCard = inspectedCard
                overlays.inspectedCardId = null
            },
            onDetachCard = {
                handSpread.reopenSpreadHandOnInspectorDismiss = false
                onDispatchAction(GameAction.AttachCard(sourceCardId = inspectedCard.instanceId, targetCardId = null))
            },
            onModifyCounter = { type, delta ->
                handSpread.reopenSpreadHandOnInspectorDismiss = false
                onDispatchAction(GameAction.ModifyCounter(inspectedCard.instanceId, type, delta))
            },
            onAdjustTempPt = { pDelta, tDelta, reset ->
                handSpread.reopenSpreadHandOnInspectorDismiss = false
                onDispatchAction(
                    GameAction.UpdateCardMetadata(
                        instanceId = inspectedCard.instanceId,
                        powerModDelta = pDelta,
                        toughnessModDelta = tDelta,
                        resetTempPt = reset
                    )
                )
            },
            onToggleDoesNotUntap = {
                handSpread.reopenSpreadHandOnInspectorDismiss = false
                onDispatchAction(
                    GameAction.UpdateCardMetadata(
                        instanceId = inspectedCard.instanceId,
                        toggleDoesNotUntap = true
                    )
                )
            },
            onSetAnnotation = { text ->
                handSpread.reopenSpreadHandOnInspectorDismiss = false
                onDispatchAction(
                    GameAction.UpdateCardMetadata(
                        instanceId = inspectedCard.instanceId,
                        setAnnotation = text,
                        updateAnnotation = true
                    )
                )
            },
            onTransformOrFlip = { toggleFaceDown ->
                handSpread.reopenSpreadHandOnInspectorDismiss = false
                onDispatchAction(
                    GameAction.TransformCard(
                        instanceId = inspectedCard.instanceId,
                        toggleFaceDown = toggleFaceDown
                    )
                )
            },
            onCloneCard = {
                handSpread.reopenSpreadHandOnInspectorDismiss = false
                onDispatchAction(
                    GameAction.CloneCard(
                        sourceCardId = inspectedCard.instanceId,
                        newInstanceId = UUID.randomUUID().toString(),
                        controllerId = localPlayer.playerId
                    )
                )
                overlays.inspectedCardId = null
            },
            onSpawnLinkedToken = {
                handSpread.reopenSpreadHandOnInspectorDismiss = false
                onSpawnLinkedToken(inspectedCard)
            },
            onToggleRow = {
                handSpread.reopenSpreadHandOnInspectorDismiss = false
                val nextRow = if (inspectedCard.row == BattlefieldRow.FRONTLINE) {
                    BattlefieldRow.BACKLINE
                } else {
                    BattlefieldRow.FRONTLINE
                }
                onDispatchAction(
                    GameAction.MoveCard(
                        instanceId = inspectedCard.instanceId,
                        targetZone = GameZone.BATTLEFIELD,
                        targetRow = nextRow
                    )
                )
            },
            onGiveControlTo = { newControllerId ->
                handSpread.reopenSpreadHandOnInspectorDismiss = false
                onDispatchAction(
                    GameAction.MoveCard(
                        instanceId = inspectedCard.instanceId,
                        targetZone = GameZone.BATTLEFIELD,
                        newControllerId = newControllerId
                    )
                )
                overlays.inspectedCardId = null
            },
            onRequestControl = {
                handSpread.reopenSpreadHandOnInspectorDismiss = false
                onDispatchAction(
                    GameAction.RequestCardControl(
                        requesterId = localPlayer.playerId,
                        cardId = inspectedCard.instanceId
                    )
                )
                overlays.inspectedCardId = null
            },
            onRevealCard = {
                handSpread.reopenSpreadHandOnInspectorDismiss = false
                onDispatchAction(
                    GameAction.RevealCards(
                        playerId = localPlayer.playerId,
                        cardInstanceIds = listOf(inspectedCard.instanceId),
                        title = "Revealed Card (${inspectedCard.zone.displayName})"
                    )
                )
                overlays.inspectedCardId = null
            },
            onMoveToZone = { targetZone, enterTapped, toBottom, isFaceDown, libraryOffset ->
                handSpread.reopenSpreadHandOnInspectorDismiss = false
                onDispatchAction(
                    GameAction.MoveCard(
                        instanceId = inspectedCard.instanceId,
                        targetZone = targetZone,
                        enterTapped = enterTapped,
                        toBottomOfLibrary = toBottom,
                        isFaceDown = isFaceDown,
                        libraryOffsetFromTop = libraryOffset
                    )
                )
                overlays.inspectedCardId = null
            }
        )
    }
}
