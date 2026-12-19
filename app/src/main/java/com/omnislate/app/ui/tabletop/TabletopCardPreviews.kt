package com.omnislate.app.ui.tabletop

import androidx.compose.runtime.Composable
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameAction
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.MatchState
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.ui.HelpAndControlsDialog
import com.omnislate.app.ui.HelpGuideTab

@Composable
internal fun TabletopCardPreviews(
    overlays: TabletopOverlayState,
    matchState: MatchState,
    localPlayer: PlayerState,
    isMultiplayer: Boolean,
    siblingCardsForField: (CardInstance) -> List<CardInstance>,
    onDispatchAction: (GameAction) -> Unit
) {
    TabletopRevealShowcaseHost(
        matchState = matchState,
        localPlayerId = localPlayer.playerId,
        isMultiplayer = isMultiplayer,
        onInspectPreview = { overlays.inspectedLogCardPreview = it },
        onDispatchAction = onDispatchAction
    )

    overlays.readCardTarget?.let { card ->
        val contextCards = siblingCardsForField(card)
        val initialIdx = contextCards.indexOfFirst { it.instanceId == card.instanceId }.coerceAtLeast(0)
        ReadCardOracleDialog(
            card = card,
            cards = contextCards,
            initialIndex = initialIdx,
            isCardMasked = { candidate ->
                val ownerSeat = matchState.playerById(candidate.controllerId)
                val isTopOfOwnerLib = candidate.zone == GameZone.LIBRARY &&
                    matchState.cardsInZone(candidate.controllerId, GameZone.LIBRARY).firstOrNull()?.instanceId == candidate.instanceId
                !candidate.canViewerSeeIdentity(
                    viewerPlayerId = localPlayer.playerId,
                    isMultiplayer = isMultiplayer,
                    ownerRevealsTopCard = ownerSeat?.revealTopOfLibrary == true,
                    isTopOfLibrary = isTopOfOwnerLib
                )
            },
            onPageChanged = { current ->
                overlays.readCardTarget = current
                if (overlays.inspectedCardId != null) {
                    overlays.inspectedCardId = current.instanceId
                }
            },
            onDismiss = { overlays.readCardTarget = null }
        )
    }

    overlays.inspectedLogCardPreview?.let { previewCard ->
        val activeReveal = matchState.activeReveal?.takeIf { localPlayer.playerId !in it.dismissedByPlayerIds }
        val logContextCards = if (activeReveal != null && activeReveal.cards.any { it.instanceId == previewCard.instanceId }) {
            activeReveal.cards.map { it.toPreviewCardInstance() }
        } else {
            matchState.actionLog
                .flatMap { it.visibleMentionedCardsFor(localPlayer.playerId) }
                .distinctBy { it.instanceId }
                .map { ref ->
                    matchState.cards.firstOrNull {
                        it.instanceId == ref.instanceId &&
                            it.canViewerSeeIdentity(localPlayer.playerId, isMultiplayer)
                    } ?: ref.toPreviewCardInstance()
                }
                .ifEmpty { listOf(previewCard) }
        }
        val initialIdx = logContextCards.indexOfFirst { it.instanceId == previewCard.instanceId }.coerceAtLeast(0)
        ReadCardOracleDialog(
            card = previewCard,
            cards = logContextCards,
            initialIndex = initialIdx,
            maskIdentity = false,
            onPageChanged = { current ->
                overlays.inspectedLogCardPreview = current
            },
            onDismiss = { overlays.inspectedLogCardPreview = null }
        )
    }

    if (overlays.showHelpModal) {
        HelpAndControlsDialog(
            initialTab = HelpGuideTab.TABLETOP,
            isInMatch = true,
            onDismiss = { overlays.showHelpModal = false }
        )
    }

    overlays.pendingConfirm?.let { confirm ->
        ArenaConfirmDialog(
            title = confirm.title,
            message = confirm.message,
            confirmLabel = confirm.confirmLabel,
            confirmColor = confirm.confirmColor,
            onConfirm = confirm.onConfirm,
            onDismiss = { overlays.pendingConfirm = null }
        )
    }
}
