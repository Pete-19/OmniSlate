package com.omnislate.app.ui.tabletop

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.ui.theme.ArenaCrimson

internal enum class InspectSide {
    LEFT,
    RIGHT
}

internal data class PendingConfirmation(
    val title: String,
    val message: String,
    val confirmLabel: String,
    val confirmColor: Color = ArenaCrimson,
    val onConfirm: () -> Unit
)

/** Selections and dialogs belong to the current tabletop composition, outside the saved match. */
@Stable
internal class TabletopOverlayState {
    var inspectedCardId by mutableStateOf<String?>(null)
    var inspectSide by mutableStateOf(InspectSide.LEFT)
    var showSpreadHandModal by mutableStateOf(false)
    var zoneBrowserTarget by mutableStateOf<Pair<String, GameZone>?>(null)
    var showCountersModalForPlayerId by mutableStateOf<String?>(null)
    var scryPromptPlayerId by mutableStateOf<String?>(null)
    var activeScrySession by mutableStateOf<Triple<String, Int, List<String>>?>(null)
    var showDrawMillModalForPlayerId by mutableStateOf<String?>(null)
    var showTokenCreatorForPlayerId by mutableStateOf<String?>(null)
    var readCardTarget by mutableStateOf<CardInstance?>(null)
    var inspectedLogCardPreview by mutableStateOf<CardInstance?>(null)
    var activeMatchToolsTab by mutableStateOf<MatchToolsTab?>(null)
    var showThemePickerModal by mutableStateOf(false)
    var showHelpModal by mutableStateOf(false)
    var pendingConfirm by mutableStateOf<PendingConfirmation?>(null)
    var dismissedConcedeSignature by mutableStateOf<String?>(null)
    var pendingTargetSourceCard by mutableStateOf<CardInstance?>(null)
    var pendingAttachSourceCard by mutableStateOf<CardInstance?>(null)
    var dismissedAwayBannerSignature by mutableStateOf<String?>(null)
    var showPresenceDialog by mutableStateOf(false)
}

/** A different match always opens its hand in the default view. */
@Stable
internal class HandSpreadState {
    var spreadHandViewMode by mutableStateOf(HandSpreadViewMode.GRID)
    var reopenSpreadHandOnInspectorDismiss by mutableStateOf(false)
}
