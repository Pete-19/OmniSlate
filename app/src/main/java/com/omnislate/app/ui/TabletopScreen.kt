package com.omnislate.app.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.dp
import com.omnislate.app.data.local.OracleCard
import com.omnislate.app.data.network.PublicDeckSummary
import com.omnislate.app.data.network.RoomChatMessage
import com.omnislate.app.game.model.BattlefieldRow
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameAction
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.MatchState
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.game.model.TurnPhase
import com.omnislate.app.ui.tabletop.CenterBattleDividerStrip
import com.omnislate.app.ui.tabletop.CockatricePhaseRail
import com.omnislate.app.ui.tabletop.HandSortMode
import com.omnislate.app.ui.tabletop.HandSpreadModal
import com.omnislate.app.ui.tabletop.HandSpreadState
import com.omnislate.app.ui.tabletop.InspectSide
import com.omnislate.app.ui.practice.LocalPracticeTargets
import com.omnislate.app.ui.tabletop.InteractiveHandDock
import com.omnislate.app.ui.tabletop.MatchChatModal
import com.omnislate.app.ui.tabletop.MatchToolsAndLogModal
import com.omnislate.app.ui.tabletop.MatchToolsTab
import com.omnislate.app.ui.tabletop.OpponentHudStrip
import com.omnislate.app.ui.tabletop.PendingConfirmation
import com.omnislate.app.ui.tabletop.PlaymatBackdrop
import com.omnislate.app.ui.tabletop.PlaymatBattlefieldLane
import com.omnislate.app.ui.tabletop.PodFocusSwitcherStrip
import com.omnislate.app.ui.tabletop.PodSplitOpponentPanel
import com.omnislate.app.ui.tabletop.RightCommandHub
import com.omnislate.app.ui.tabletop.StackOverlayDrawer
import com.omnislate.app.ui.tabletop.TabletopBanners
import com.omnislate.app.ui.tabletop.TabletopCardPreviews
import com.omnislate.app.ui.tabletop.TabletopInspector
import com.omnislate.app.ui.tabletop.TabletopLifecycle
import com.omnislate.app.ui.tabletop.TabletopOverlayState
import com.omnislate.app.ui.tabletop.TabletopPresence
import com.omnislate.app.ui.tabletop.TabletopThemePickerModal
import com.omnislate.app.ui.tabletop.TabletopZoneDialogs
import com.omnislate.app.ui.tabletop.TargetingArrowsCanvasOverlay
import com.omnislate.app.ui.tabletop.TokenCreatorModal
import com.omnislate.app.ui.tabletop.ZoneBrowserModal
import com.omnislate.app.ui.theme.AppThemeId
import com.omnislate.app.ui.theme.ArenaCrimson
import com.omnislate.app.ui.theme.ArenaCyan
import com.omnislate.app.ui.theme.ArenaEmerald
import com.omnislate.app.ui.theme.ArenaGold
import com.omnislate.app.ui.theme.CardSleeveId
import com.omnislate.app.ui.theme.CustomThemeEditorTarget
import com.omnislate.app.ui.theme.CustomThemePaletteConfig
import com.omnislate.app.ui.theme.LocalTabletopPalette
import com.omnislate.app.ui.theme.PlaymatPattern
import com.omnislate.app.ui.theme.PlaymatPatternCanvas
import com.omnislate.app.ui.theme.SavedCustomThemeSlot
import com.omnislate.app.ui.theme.TabletopThemeId
import java.io.File
import java.util.UUID
import kotlin.math.hypot
import kotlin.random.Random
import kotlinx.coroutines.delay

internal val ARROW_COLOR_PRESETS = listOf(
    0xFFEF4444L to "Attack / Target",
    0xFF38BDF8L to "Block",
    0xFFF5B041L to "Trigger",
    0xFF34D399L to "Support"
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TabletopScreen(
    matchState: MatchState,
    onDispatchAction: (GameAction) -> Unit,
    onSpawnLinkedToken: (CardInstance) -> Unit,
    onExitToHome: () -> Unit,
    localPlayerId: String = MainViewModel.LOCAL_PLAYER_ID,
    canUndo: Boolean = false,
    isMultiplayer: Boolean = false,
    areAllPlayersPresent: Boolean = true,
    presentPlayerIds: Set<String> = emptySet(),
    isGuestPeer: Boolean = false,
    inFlightActionId: String? = null,
    guestQueueFull: Boolean = false,
    readElapsedSeconds: () -> Long = { matchState.elapsedMatchSeconds },
    onSpawnCustomTokens: (
        controllerId: String,
        name: String,
        typeLine: String,
        power: String?,
        toughness: String?,
        oracleText: String?,
        count: Int,
        enterTapped: Boolean
    ) -> Unit = { controllerId, name, typeLine, power, toughness, oracleText, count, enterTapped ->
        repeat(count.coerceAtLeast(1)) {
            onDispatchAction(
                GameAction.SpawnToken(
                    instanceId = UUID.randomUUID().toString(),
                    controllerId = controllerId,
                    name = name,
                    typeLine = typeLine,
                    oracleText = oracleText,
                    power = power,
                    toughness = toughness,
                    enterTapped = enterTapped
                )
            )
        }
    },
    onSearchTokens: suspend (String) -> List<OracleCard> = { emptyList() },
    onSpawnOracleToken: (
        controllerId: String,
        tokenCard: OracleCard,
        count: Int,
        enterTapped: Boolean
    ) -> Unit = { controllerId, tokenCard, count, enterTapped ->
        repeat(count.coerceAtLeast(1)) {
            onDispatchAction(
                GameAction.SpawnToken(
                    instanceId = UUID.randomUUID().toString(),
                    controllerId = controllerId,
                    name = tokenCard.name,
                    manaCost = tokenCard.manaCost,
                    typeLine = tokenCard.typeLine.ifBlank { "Token" },
                    oracleText = tokenCard.oracleText,
                    power = tokenCard.power?.takeIf { it.isNotBlank() },
                    toughness = tokenCard.toughness?.takeIf { it.isNotBlank() },
                    imageUri = tokenCard.imageUriNormal,
                    oracleId = tokenCard.oracleId,
                    enterTapped = enterTapped
                )
            )
        }
    },
    onUndo: () -> Unit = {},
    chatMessages: List<RoomChatMessage> = emptyList(),
    onSendChatMessage: (String) -> Unit = {},
    onRestartMatch: () -> Unit = {},
    onReturnToRoom: () -> Unit = {},
    onRequestSync: () -> Unit = {},
    onTabletopPresenceChanged: (Boolean) -> Unit = {},
    onToggleAbsentPlayerExemption: (playerId: String, exempt: Boolean) -> Unit = { _, _ -> },
    onOpenMultiplayerLobby: () -> Unit = {},
    keepScreenOn: Boolean = true,
    showActionTicker: Boolean = true,
    appThemeId: AppThemeId = AppThemeId.ARENA_GOLD,
    tabletopThemeId: TabletopThemeId = TabletopThemeId.COMMANDER_ART,
    customThemeColors: CustomThemePaletteConfig = CustomThemePaletteConfig(),
    customPlaymatPath: String? = null,
    playmatDimAlpha: Float = 0.62f,
    cardSleeveId: CardSleeveId = CardSleeveId.CLASSIC_ARCANE,
    savedCustomThemes: List<SavedCustomThemeSlot> = emptyList(),
    activeDeckThemeNotice: String? = null,
    activeDeckCoverCardName: String? = null,
    activeDeckCoverImageUri: String? = null,
    activeDeckFallbackCoverUri: String? = null,
    onSelectMenuTheme: (AppThemeId) -> Unit = {},
    onSelectTabletopTheme: (TabletopThemeId) -> Unit = {},
    onSelectPlaymatPattern: (PlaymatPattern?) -> Unit = {},
    onPlaymatPatternIntensityChange: (Float) -> Unit = {},
    onSelectCardSleeve: (CardSleeveId) -> Unit = {},
    onUpdateCustomThemeColors: (CustomThemeEditorTarget, CustomThemePaletteConfig) -> Unit = { _, _ -> },
    onSaveCustomThemeSlot: (String, CustomThemePaletteConfig) -> Unit = { _, _ -> },
    onDeleteCustomThemeSlot: (String) -> Unit = {},
    onImportCustomPlaymatUri: (Uri, (String) -> Unit) -> Unit = { _, _ -> },
    onClearCustomPlaymat: ((String) -> Unit) -> Unit = {},
    onPlaymatDimAlphaChange: (Float) -> Unit = {},
    showFirstMatchQuickTip: Boolean = false,
    onDismissFirstMatchQuickTip: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    TabletopLifecycle(matchState.matchId, keepScreenOn, isGuestPeer, onTabletopPresenceChanged, onRequestSync)

    val practice = LocalPracticeTargets.current
    val localPlayer = matchState.playerById(localPlayerId)
        ?: matchState.players.firstOrNull()
        ?: PlayerState(playerId = localPlayerId, name = "You")

    val allOpponents = remember(matchState.players, localPlayer.playerId) {
        matchState.players.filter { it.playerId != localPlayer.playerId }
    }
    var showMatchChatModal by remember { mutableStateOf(false) }
    var lastSeenChatCount by remember(matchState.matchId) { mutableIntStateOf(chatMessages.size) }
    LaunchedEffect(showMatchChatModal, chatMessages.size) {
        if (showMatchChatModal || chatMessages.size < lastSeenChatCount) {
            lastSeenChatCount = chatMessages.size
        }
    }
    val unreadChatCount = (chatMessages.size - lastSeenChatCount).coerceAtLeast(0)
    val isPodMode = allOpponents.size > 1
    var focusedOpponentId by remember(matchState.matchId, localPlayer.playerId) {
        mutableStateOf<String?>(null)
    }
    val activeFocusedOpponent = remember(focusedOpponentId, allOpponents) {
        focusedOpponentId?.let { id -> allOpponents.firstOrNull { it.playerId == id } }
    }

    val opponentPlayer = activeFocusedOpponent
        ?: allOpponents.firstOrNull()
        ?: PlayerState(playerId = MainViewModel.OPPONENT_PLAYER_ID, name = "Goldfish Opponent")

    // Pre-index all cards by (controllerId, zone) once per state update for O(1) 4-player lookups
    val cardsByPlayerAndZone = remember(matchState.cards) {
        matchState.cards.groupBy { it.controllerId to it.zone }
    }
    val cardControllerById = remember(matchState.cards) {
        matchState.cards.associate { it.instanceId to it.controllerId }
    }
    fun zoneCards(playerId: String, zone: GameZone): List<CardInstance> =
        cardsByPlayerAndZone[playerId to zone].orEmpty()

    val stackCards = remember(matchState.cards) {
        matchState.stackCards()
    }

    val visibleCardIds = remember(
        cardsByPlayerAndZone,
        stackCards,
        localPlayer.playerId,
        opponentPlayer.playerId,
        isPodMode,
        activeFocusedOpponent?.playerId,
        allOpponents
    ) {
        buildSet {
            zoneCards(localPlayer.playerId, GameZone.BATTLEFIELD).forEach { add(it.instanceId) }
            stackCards.forEach { add(it.instanceId) }
            if (!isPodMode) {
                zoneCards(opponentPlayer.playerId, GameZone.BATTLEFIELD).forEach { add(it.instanceId) }
            } else if (activeFocusedOpponent != null) {
                zoneCards(activeFocusedOpponent.playerId, GameZone.BATTLEFIELD).forEach { add(it.instanceId) }
            } else {
                allOpponents.forEach { opp ->
                    zoneCards(opp.playerId, GameZone.BATTLEFIELD).forEach { add(it.instanceId) }
                }
            }
        }
    }

    val overlays = remember { TabletopOverlayState() }
    val handSpread = remember(matchState.matchId) { HandSpreadState() }

    var selectedHandCardId by remember { mutableStateOf<String?>(null) }
    var isHandCollapsed by remember { mutableStateOf(false) }

    var handSortMode by remember { mutableStateOf(HandSortMode.DRAWN) }
    var isDraggingHandCard by remember { mutableStateOf(false) }

    var playmatStatusMessage by remember { mutableStateOf<String?>(null) }
    val customPlaymatLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { imageUri ->
        if (imageUri != null) {
            onImportCustomPlaymatUri(imageUri) { msg ->
                playmatStatusMessage = msg
            }
        }
    }

    // Persistent multiplayer: never lock or pause the tabletop when a peer leaves the app screen.
    // Instead, show a subtle non-blocking "Away" notice and silently resync whenever the Host returns.
    val awayPlayers = remember(
        matchState.players,
        matchState.concededPlayerIds,
        presentPlayerIds,
        localPlayer.playerId,
        isMultiplayer
    ) {
        if (!isMultiplayer) {
            emptyList()
        } else {
            matchState.players.filter { seat ->
                seat.playerId != localPlayer.playerId &&
                    seat.playerId !in matchState.concededPlayerIds &&
                    seat.playerId !in presentPlayerIds
            }
        }
    }
    val awayPlayerIds = remember(awayPlayers) {
        awayPlayers.map { it.playerId }.toSet()
    }
    val hostSeatId = matchState.hostPlayerId ?: matchState.players.firstOrNull()?.playerId
    val isHostCurrentlyAway = isMultiplayer && isGuestPeer && hostSeatId != null && hostSeatId in awayPlayerIds
    val awayBannerSignature = remember(matchState.matchId, awayPlayerIds) {
        if (awayPlayerIds.isEmpty()) null
        else "${matchState.matchId}:${awayPlayerIds.sorted().joinToString(",")}"
    }

    // A quick acknowledgement never flashes a connection warning. Keep retrying the same ID
    // even when the host is still marked present (e.g. switching between Wi-Fi and mobile data).
    var slowReply by remember(matchState.matchId, inFlightActionId) { mutableStateOf(false) }
    LaunchedEffect(isGuestPeer, inFlightActionId) {
        if (isGuestPeer && inFlightActionId != null) {
            delay(2_500L)
            slowReply = true
        }
    }
    val waitingForHost = isGuestPeer && (isHostCurrentlyAway || slowReply || guestQueueFull)
    LaunchedEffect(waitingForHost, matchState.matchId) {
        if (!slowReply) delay(3_500L)
        while (waitingForHost) {
            onRequestSync()
            delay(3_500L)
        }
    }

    fun requestExitToHome() {
        overlays.pendingConfirm = PendingConfirmation(
            title = "Exit Match to Home?",
            message = "Leave the current tabletop screen and return to the Home menu?",
            confirmLabel = "Exit to Home",
            confirmColor = ArenaCrimson,
            onConfirm = onExitToHome
        )
    }

    BackHandler(onBack = { requestExitToHome() })
    var selectedArrowColorHex by remember { mutableLongStateOf(0xFFEF4444L) }
    var hasManualArrowColor by remember { mutableStateOf(false) }
    var dragArrowSourceId by remember { mutableStateOf<String?>(null) }
    var dragArrowEndOffset by remember { mutableStateOf<Offset?>(null) }
    var rootBoxCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val targetBoundsInRoot = remember { mutableStateMapOf<String, Rect>() }

    fun chooseArrowColor(hex: Long) {
        hasManualArrowColor = true
        selectedArrowColorHex = hex
    }

    fun effectiveArrowColor(): Long {
        return if (!hasManualArrowColor && matchState.currentPhase == TurnPhase.BLOCKERS && selectedArrowColorHex == 0xFFEF4444L) {
            0xFF38BDF8L
        } else {
            selectedArrowColorHex
        }
    }

    fun updateTargetBounds(targetId: String, coords: LayoutCoordinates) {
        if (!coords.isAttached) return
        val rootCoords = rootBoxCoordinates
        val topLeftInRoot = if (rootCoords != null && rootCoords.isAttached) {
            rootCoords.localPositionOf(coords, Offset.Zero)
        } else {
            coords.positionInWindow()
        }
        val size = coords.size
        targetBoundsInRoot[targetId] = Rect(
            left = topLeftInRoot.x,
            top = topLeftInRoot.y,
            right = topLeftInRoot.x + size.width,
            bottom = topLeftInRoot.y + size.height
        )
    }

    fun findTargetIdAtOffset(pointInRoot: Offset, excludeId: String): String? {
        fun isValidInteractiveTarget(id: String): Boolean =
            id != excludeId && (id.startsWith("PLAYER_") || id in visibleCardIds)

        targetBoundsInRoot.entries.firstOrNull { (id, rect) ->
            isValidInteractiveTarget(id) && rect.contains(pointInRoot)
        }?.let { return it.key }

        var bestId: String? = null
        var bestDist = 64f
        for ((id, rect) in targetBoundsInRoot) {
            if (!isValidInteractiveTarget(id)) continue
            val center = rect.center
            val dist = hypot(pointInRoot.x - center.x, pointInRoot.y - center.y)
            if (dist < bestDist) {
                bestDist = dist
                bestId = id
            }
        }
        return bestId
    }

    fun handleInteractiveSelection(targetId: String): Boolean {
        val attachSource = overlays.pendingAttachSourceCard
        if (attachSource != null) {
            if (!targetId.startsWith("PLAYER_") && attachSource.instanceId != targetId) {
                onDispatchAction(
                    GameAction.AttachCard(
                        sourceCardId = attachSource.instanceId,
                        targetCardId = targetId
                    )
                )
            }
            overlays.pendingAttachSourceCard = null
            return true
        }

        val arrowSource = overlays.pendingTargetSourceCard
        if (arrowSource != null) {
            if (arrowSource.instanceId != targetId) {
                onDispatchAction(
                    GameAction.AddArrow(
                        arrowId = UUID.randomUUID().toString(),
                        sourceCardId = arrowSource.instanceId,
                        targetId = targetId,
                        colorHex = effectiveArrowColor()
                    )
                )
            }
            overlays.pendingTargetSourceCard = null
            return true
        }
        return false
    }

    fun inspectOpponentCard(card: CardInstance) {
        overlays.inspectSide = InspectSide.RIGHT
        overlays.inspectedCardId = card.instanceId
    }

    fun inspectLocalCard(card: CardInstance) {
        overlays.inspectSide = InspectSide.LEFT
        overlays.inspectedCardId = card.instanceId
    }

    fun tapOpponentCard(card: CardInstance) {
        if (handleInteractiveSelection(card.instanceId)) return
        if (!isMultiplayer || card.controllerId == localPlayer.playerId) {
            onDispatchAction(GameAction.TapCard(card.instanceId))
        } else {
            inspectOpponentCard(card)
        }
    }

    fun tapLocalCard(card: CardInstance) {
        if (!handleInteractiveSelection(card.instanceId)) {
            onDispatchAction(GameAction.TapCard(card.instanceId))
        }
    }

    fun startArrowDrag(id: String, start: Offset) {
        dragArrowSourceId = id
        dragArrowEndOffset = start
    }

    fun finishArrowDrag(sourceId: String, endPos: Offset, allowed: Boolean) {
        if (allowed) {
            val targetId = findTargetIdAtOffset(endPos, excludeId = sourceId)
            if (targetId != null) {
                onDispatchAction(
                    GameAction.AddArrow(
                        arrowId = UUID.randomUUID().toString(),
                        sourceCardId = sourceId,
                        targetId = targetId,
                        colorHex = effectiveArrowColor()
                    )
                )
            } else {
                practice?.showAlternative = true
            }
        }
        dragArrowSourceId = null
        dragArrowEndOffset = null
    }

    val arrowCardIds = remember(matchState.arrows) {
        buildSet {
            matchState.arrows.forEach {
                add(it.sourceCardId)
                add(it.targetId)
            }
        }
    }

    val inspectedCard = remember(matchState.cards, overlays.inspectedCardId) {
        matchState.cards.firstOrNull { it.instanceId == overlays.inspectedCardId }
    }

    val opponentBattlefield = zoneCards(opponentPlayer.playerId, GameZone.BATTLEFIELD)
    val opponentLibrary = zoneCards(opponentPlayer.playerId, GameZone.LIBRARY)
    val localBattlefield = zoneCards(localPlayer.playerId, GameZone.BATTLEFIELD)
    val localLibrary = zoneCards(localPlayer.playerId, GameZone.LIBRARY)
    val rawLocalHand = zoneCards(localPlayer.playerId, GameZone.HAND)
    val localHand = remember(rawLocalHand, handSortMode) {
        when (handSortMode) {
            HandSortMode.DRAWN -> rawLocalHand
            HandSortMode.MANA -> rawLocalHand.sortedWith(
                compareBy(
                    { if (it.isLandCard()) -1 else PublicDeckSummary.estimateManaValue(it.manaCost) },
                    { it.name }
                )
            )
            HandSortMode.NAME -> rawLocalHand.sortedBy { it.name }
            HandSortMode.TYPE -> rawLocalHand.sortedWith(compareBy({ it.isLandCard() }, { it.typeLine }, { it.name }))
        }
    }

    fun siblingCardsForField(targetCard: CardInstance): List<CardInstance> {
        val scrySession = overlays.activeScrySession
        if (scrySession != null && targetCard.instanceId in scrySession.third) {
            val lib = matchState.cardsInZone(scrySession.first, GameZone.LIBRARY)
            val lockedSet = scrySession.third.toSet()
            return lib.filter { it.instanceId in lockedSet }.ifEmpty { listOf(targetCard) }
        }
        return when (targetCard.zone) {
            GameZone.HAND -> {
                if (targetCard.controllerId == localPlayer.playerId) {
                    localHand.ifEmpty { listOf(targetCard) }
                } else if (!isMultiplayer) {
                    matchState.cardsInZone(targetCard.controllerId, GameZone.HAND).ifEmpty { listOf(targetCard) }
                } else {
                    listOf(targetCard)
                }
            }
            GameZone.BATTLEFIELD -> {
                listOf(targetCard)
            }
            GameZone.STACK -> {
                stackCards.ifEmpty { listOf(targetCard) }
            }
            GameZone.LIBRARY -> {
                val lib = matchState.cardsInZone(targetCard.controllerId, GameZone.LIBRARY)
                val ownerSeat = matchState.playerById(targetCard.controllerId)
                val topId = lib.firstOrNull()?.instanceId
                lib.filter { c ->
                    c.instanceId == targetCard.instanceId ||
                        c.canViewerSeeIdentity(
                            viewerPlayerId = localPlayer.playerId,
                            isMultiplayer = isMultiplayer,
                            ownerRevealsTopCard = ownerSeat?.revealTopOfLibrary == true,
                            isTopOfLibrary = c.instanceId == topId
                        )
                }.ifEmpty { listOf(targetCard) }
            }
            else -> {
                matchState.cardsInZone(targetCard.controllerId, targetCard.zone).ifEmpty { listOf(targetCard) }
            }
        }
    }

    val isSelectionModeActive = overlays.pendingTargetSourceCard != null || overlays.pendingAttachSourceCard != null
    val tabletopPalette = LocalTabletopPalette.current

    val commanderBackdropUri = remember(
        matchState.cards,
        localPlayer.playerId,
        activeDeckCoverCardName,
        activeDeckCoverImageUri,
        activeDeckFallbackCoverUri
    ) {
        val localNonTokenCards = matchState.cards.filter {
            !it.isToken && it.ownerId == localPlayer.playerId
        }
        val inMatchCommanderUri = localNonTokenCards.firstOrNull {
            (it.isCommander || it.zone == GameZone.COMMAND) && !it.imageUri.isNullOrBlank()
        }?.imageUri
        val explicitCoverMatchesThisMatch = !activeDeckCoverImageUri.isNullOrBlank() && (
            inMatchCommanderUri == null ||
                (!activeDeckCoverCardName.isNullOrBlank() &&
                    localNonTokenCards.any { it.name.equals(activeDeckCoverCardName, ignoreCase = true) }) ||
                localNonTokenCards.any { it.imageUri == activeDeckCoverImageUri }
            )
        when {
            explicitCoverMatchesThisMatch -> activeDeckCoverImageUri
            !inMatchCommanderUri.isNullOrBlank() -> inMatchCommanderUri
            !activeDeckFallbackCoverUri.isNullOrBlank() -> activeDeckFallbackCoverUri
            else -> localNonTokenCards.firstOrNull { !it.imageUri.isNullOrBlank() }?.imageUri
        }
    }
    val customPlaymatFile = remember(customPlaymatPath, tabletopThemeId) {
        if (tabletopThemeId == TabletopThemeId.CUSTOM_IMAGE && !customPlaymatPath.isNullOrBlank()) {
            File(customPlaymatPath).takeIf { it.exists() }
        } else {
            null
        }
    }
    val hasActiveImageBackdrop = (tabletopThemeId == TabletopThemeId.COMMANDER_ART && !commanderBackdropUri.isNullOrBlank()) ||
        (tabletopThemeId == TabletopThemeId.CUSTOM_IMAGE && customPlaymatFile != null)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        tabletopPalette.bgTop,
                        tabletopPalette.bgMiddle,
                        tabletopPalette.bgBottom
                    )
                )
            )
            .onGloballyPositioned { coords ->
                rootBoxCoordinates = coords
            }
    ) {
        PlaymatBackdrop(
            tabletopThemeId = tabletopThemeId,
            commanderBackdropUri = commanderBackdropUri,
            customPlaymatFile = customPlaymatFile,
            playmatDimAlpha = playmatDimAlpha,
            tabletopPalette = tabletopPalette
        )

        // 3-Column Cockatrice Landscape Tabletop: Phase Rail | Dual Playmat + Hand | Command Hub
        Row(
            modifier = Modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .safeDrawingPadding()
        ) {
            // 1. Left Cockatrice Interactive Phase Rail
            val canAdvancePhases = !isMultiplayer || matchState.activePlayerId == localPlayer.playerId
            val activeTurnSeat = matchState.playerById(matchState.activePlayerId)
            CockatricePhaseRail(
                turnNumber = matchState.turnNumber,
                waitingForHost = waitingForHost,
                queueFull = isGuestPeer && guestQueueFull,
                readElapsedSeconds = readElapsedSeconds,
                currentPhase = matchState.currentPhase,
                isLocalPlayerTurn = matchState.activePlayerId == localPlayer.playerId,
                canControlPhases = canAdvancePhases,
                activePlayerShortName = if (isPodMode) activeTurnSeat?.name else null,
                activePlayerSeatColor = if (isPodMode && activeTurnSeat != null) {
                    seatAccentColor(activeTurnSeat.seatColorIndex)
                } else {
                    null
                },
                onOpenActionLog = { overlays.activeMatchToolsTab = MatchToolsTab.LOG },
                onSelectPhase = { targetPhase ->
                    if (canAdvancePhases) {
                        onDispatchAction(GameAction.AdvancePhase(passTurn = false, targetPhase = targetPhase))
                    }
                },
                onPassTurn = {
                    if (canAdvancePhases) {
                        onDispatchAction(GameAction.AdvancePhase(passTurn = true))
                    }
                },
                onSendPriorityAlert = {
                    onDispatchAction(
                        GameAction.SendPriorityAlert(
                            playerId = localPlayer.playerId,
                            message = "Holds priority / In response!"
                        )
                    )
                }
            )

            // 2. Center Dual Playmat + Floating Hand Overlay (Constant Playmat Height)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(
                        enabled = selectedHandCardId != null,
                        indication = null,
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    ) {
                        selectedHandCardId = null
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (isPodMode && activeFocusedOpponent == null) {
                        // 3-4 Player Pod Split View: 2 or 3 side-by-side opponent battlefields with Tap-to-Focus Zoom
                        val activeAlertSenderIds = remember(matchState.activePriorityAlerts, matchState.activePriorityAlert) {
                            matchState.effectivePriorityAlerts().map { it.senderPlayerId }.toSet()
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.47f),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            allOpponents.forEach { opp ->
                                val oppBf = zoneCards(opp.playerId, GameZone.BATTLEFIELD)
                                val oppLib = zoneCards(opp.playerId, GameZone.LIBRARY)
                                PodSplitOpponentPanel(
                                    opponent = opp,
                                    battlefieldCards = oppBf,
                                    topLibraryCard = oppLib.firstOrNull()?.takeIf { opp.revealTopOfLibrary },
                                    commandCount = zoneCards(opp.playerId, GameZone.COMMAND).size,
                                    libraryCount = oppLib.size,
                                    handCount = zoneCards(opp.playerId, GameZone.HAND).size,
                                    graveyardCount = zoneCards(opp.playerId, GameZone.GRAVEYARD).size,
                                    exileCount = zoneCards(opp.playerId, GameZone.EXILE).size,
                                    isActiveTurn = matchState.activePlayerId == opp.playerId,
                                    isConceded = opp.playerId in matchState.concededPlayerIds,
                                    isAway = isMultiplayer && opp.playerId !in presentPlayerIds && opp.playerId !in matchState.concededPlayerIds,
                                    hasPriorityAlert = opp.playerId in activeAlertSenderIds,
                                    isMultiplayer = isMultiplayer,
                                    isTargetSelectionActive = overlays.pendingTargetSourceCard != null,
                                    isSelectionHighlight = isSelectionModeActive,
                                    arrowCardIds = arrowCardIds,
                                    onZoomFocus = {
                                        // IMPORTANT: Preserve active arrow/attach targeting while zooming in!
                                        focusedOpponentId = opp.playerId
                                    },
                                    onLifeBadgePositioned = { coords ->
                                        updateTargetBounds("PLAYER_${opp.playerId}", coords)
                                    },
                                    onLifeBadgeTapped = {
                                        if (!handleInteractiveSelection("PLAYER_${opp.playerId}")) {
                                            overlays.showCountersModalForPlayerId = opp.playerId
                                        }
                                    },
                                    onLifeDelta = { delta ->
                                        if (!handleInteractiveSelection("PLAYER_${opp.playerId}") && !isMultiplayer) {
                                            onDispatchAction(GameAction.UpdateLife(opp.playerId, delta))
                                        }
                                    },
                                    onOpenCountersModal = { overlays.showCountersModalForPlayerId = opp.playerId },
                                    onInspectRevealedTopCard = { revealedTop ->
                                        overlays.inspectSide = InspectSide.RIGHT
                                        overlays.inspectedCardId = revealedTop.instanceId
                                    },
                                    onOpenZone = { zone ->
                                        val isPublicZone = zone == GameZone.GRAVEYARD ||
                                            zone == GameZone.EXILE ||
                                            zone == GameZone.COMMAND
                                        if (!isMultiplayer || isPublicZone) {
                                            overlays.zoneBrowserTarget = opp.playerId to zone
                                        }
                                    },
                                    onTapCard = ::tapOpponentCard,
                                    onLongPressCard = ::inspectOpponentCard,
                                    onCardPositioned = ::updateTargetBounds,
                                    rootCoordinatesProvider = { rootBoxCoordinates },
                                    onStartArrowDrag = { id, start -> if (!isMultiplayer) startArrowDrag(id, start) },
                                    onUpdateArrowDrag = { pos -> if (!isMultiplayer) dragArrowEndOffset = pos },
                                    onEndArrowDrag = { sourceId, endPos -> finishArrowDrag(sourceId, endPos, !isMultiplayer) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                        }
                    } else {
                        // 1v1 Standard Layout OR 3-4P Tap-to-Focus Zoomed Opponent Layout
                        if (isPodMode && activeFocusedOpponent != null) {
                            PodFocusSwitcherStrip(
                                allOpponents = allOpponents,
                                focusedOpponentId = activeFocusedOpponent.playerId,
                                activeTurnPlayerId = matchState.activePlayerId,
                                concededPlayerIds = matchState.concededPlayerIds,
                                awayPlayerIds = awayPlayerIds,
                                battlefieldCountByPlayer = { pid -> zoneCards(pid, GameZone.BATTLEFIELD).size },
                                handCountByPlayer = { pid -> zoneCards(pid, GameZone.HAND).size },
                                isTargetSelectionActive = overlays.pendingTargetSourceCard != null,
                                onExitFocusToPodSplit = {
                                    // IMPORTANT: Preserve active arrow/attach targeting while zooming back out!
                                    focusedOpponentId = null
                                },
                                onFocusOpponent = { seat ->
                                    // IMPORTANT: Preserve active arrow/attach targeting while switching focused seat!
                                    focusedOpponentId = seat.playerId
                                },
                                onOpponentPillPositioned = { pid, coords ->
                                    // Non-focused opponents anchor cross-seat arrows to their switcher pill
                                    if (pid != activeFocusedOpponent.playerId) {
                                        updateTargetBounds("PLAYER_$pid", coords)
                                    }
                                },
                                onTargetOpponentLife = { seat ->
                                    if (!handleInteractiveSelection("PLAYER_${seat.playerId}")) {
                                        focusedOpponentId = seat.playerId
                                    }
                                }
                            )
                        }

                        // Opponent HUD Strip
                        OpponentHudStrip(
                            opponent = opponentPlayer,
                            allOpponents = if (isPodMode) listOf(opponentPlayer) else allOpponents,
                            isMultiplayer = isMultiplayer,
                            isOpponentActiveTurn = matchState.activePlayerId == opponentPlayer.playerId,
                            isOpponentAway = opponentPlayer.playerId in awayPlayerIds,
                            onAwayBadgeTapped = { overlays.showPresenceDialog = true },
                            topLibraryCard = opponentLibrary.firstOrNull()?.takeIf { opponentPlayer.revealTopOfLibrary },
                            commandCount = zoneCards(opponentPlayer.playerId, GameZone.COMMAND).size,
                            libraryCount = opponentLibrary.size,
                            handCount = zoneCards(opponentPlayer.playerId, GameZone.HAND).size,
                            graveyardCount = zoneCards(opponentPlayer.playerId, GameZone.GRAVEYARD).size,
                            exileCount = zoneCards(opponentPlayer.playerId, GameZone.EXILE).size,
                            isTargetSelectionActive = overlays.pendingTargetSourceCard != null,
                            onSelectOpponent = { focusedOpponentId = it.playerId },
                            onLifeBadgePositioned = { coords ->
                                updateTargetBounds("PLAYER_${opponentPlayer.playerId}", coords)
                            },
                            onLifeBadgeTapped = {
                                if (!handleInteractiveSelection("PLAYER_${opponentPlayer.playerId}")) {
                                    overlays.showCountersModalForPlayerId = opponentPlayer.playerId
                                }
                            },
                            onLifeDelta = { delta ->
                                if (!handleInteractiveSelection("PLAYER_${opponentPlayer.playerId}") && !isMultiplayer) {
                                    onDispatchAction(GameAction.UpdateLife(opponentPlayer.playerId, delta))
                                }
                            },
                            onOpenCountersModal = { overlays.showCountersModalForPlayerId = opponentPlayer.playerId },
                            onOpponentDraw = {
                                if (!isMultiplayer) {
                                    onDispatchAction(GameAction.DrawCard(opponentPlayer.playerId, 1))
                                }
                            },
                            onOpponentUntapAll = {
                                if (!isMultiplayer) {
                                    onDispatchAction(GameAction.UntapAll(opponentPlayer.playerId))
                                }
                            },
                            onOpponentTokenModal = {
                                if (!isMultiplayer) {
                                    overlays.showTokenCreatorForPlayerId = opponentPlayer.playerId
                                }
                            },
                            onInspectRevealedTopCard = { revealedTop ->
                                overlays.inspectSide = InspectSide.RIGHT
                                overlays.inspectedCardId = revealedTop.instanceId
                            },
                            onOpenZone = { zone ->
                                val isPublicZone = zone == GameZone.GRAVEYARD ||
                                    zone == GameZone.EXILE ||
                                    zone == GameZone.COMMAND
                                if (!isMultiplayer || isPublicZone) {
                                    overlays.zoneBrowserTarget = opponentPlayer.playerId to zone
                                }
                            }
                        )

                        // Opponent Playmat Container (Constant Full Height — Backline on Top, Frontline on Bottom)
                        val opponentIsActive = matchState.activePlayerId == opponentPlayer.playerId
                        val opponentAccent = if (isPodMode) {
                            seatAccentColor(opponentPlayer.seatColorIndex)
                        } else {
                            ArenaCrimson
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = tabletopPalette.playmatSurface.copy(
                                alpha = if (hasActiveImageBackdrop) 0.48f else 0.78f
                            ),
                            border = BorderStroke(
                                width = if (opponentIsActive) 1.5.dp else 1.dp,
                                color = if (opponentIsActive) opponentAccent.copy(alpha = 0.65f) else tabletopPalette.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.45f)
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                PlaymatPatternCanvas(
                                    palette = tabletopPalette,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 4.dp, vertical = 3.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                PlaymatBattlefieldLane(
                                    laneTitle = "LANDS & SUPPORT",
                                    cards = opponentBattlefield.filter { it.row == BattlefieldRow.BACKLINE },
                                    allControllerBattlefield = opponentBattlefield,
                                    arrowCardIds = arrowCardIds,
                                    splitLandsAndOthers = true,
                                    isSelectionHighlight = isSelectionModeActive,
                                    cardHeight = 58.dp,
                                    onTapCard = ::tapOpponentCard,
                                    onLongPressCard = ::inspectOpponentCard,
                                    onCardPositioned = ::updateTargetBounds,
                                    rootCoordinatesProvider = { rootBoxCoordinates },
                                    onStartArrowDrag = { id, start -> if (!isMultiplayer) startArrowDrag(id, start) },
                                    onUpdateArrowDrag = { pos -> if (!isMultiplayer) dragArrowEndOffset = pos },
                                    onEndArrowDrag = { sourceId, endPos -> finishArrowDrag(sourceId, endPos, !isMultiplayer) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                )

                                PlaymatBattlefieldLane(
                                    laneTitle = "FRONTLINE",
                                    cards = opponentBattlefield.filter { it.row == BattlefieldRow.FRONTLINE },
                                    allControllerBattlefield = opponentBattlefield,
                                    arrowCardIds = arrowCardIds,
                                    splitLandsAndOthers = false,
                                    isSelectionHighlight = isSelectionModeActive,
                                    cardHeight = 64.dp,
                                    onTapCard = ::tapOpponentCard,
                                    onLongPressCard = ::inspectOpponentCard,
                                    onCardPositioned = ::updateTargetBounds,
                                    rootCoordinatesProvider = { rootBoxCoordinates },
                                    onStartArrowDrag = { id, start -> if (!isMultiplayer) startArrowDrag(id, start) },
                                    onUpdateArrowDrag = { pos -> if (!isMultiplayer) dragArrowEndOffset = pos },
                                    onEndArrowDrag = { sourceId, endPos -> finishArrowDrag(sourceId, endPos, !isMultiplayer) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                )
                            }
                            }
                        }
                    }

                    // Center Battle Line & Live Cockatrice Action Ticker
                    CenterBattleDividerStrip(
                        activePlayerName = matchState.playerById(matchState.activePlayerId)?.name ?: "Player",
                        currentPhase = matchState.currentPhase,
                        latestLogMessage = if (showActionTicker) {
                            matchState.actionLog.lastOrNull()?.let {
                                "${it.actorName}: ${it.visibleMessageFor(localPlayer.playerId)}"
                            }
                        } else {
                            null
                        },
                        arrowCount = matchState.arrows.size,
                        selectedArrowColorHex = effectiveArrowColor(),
                        onSelectArrowColor = ::chooseArrowColor,
                        onClearArrows = { onDispatchAction(GameAction.ClearAllArrows()) },
                        onOpenLog = { overlays.activeMatchToolsTab = MatchToolsTab.LOG }
                    )

                    // Your Playmat Container (Constant Full Height — Frontline on Top, Backline on Bottom)
                    val localIsActive = matchState.activePlayerId == localPlayer.playerId
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = tabletopPalette.playmatSurface.copy(
                            alpha = if (hasActiveImageBackdrop) 0.50f else 0.80f
                        ),
                        border = BorderStroke(
                            width = if (localIsActive) 1.5.dp else 1.dp,
                            color = if (localIsActive) tabletopPalette.accentPrimary.copy(alpha = 0.55f) else tabletopPalette.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.55f)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            PlaymatPatternCanvas(
                                palette = tabletopPalette,
                                modifier = Modifier.fillMaxSize()
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 4.dp, vertical = 3.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                            PlaymatBattlefieldLane(
                                laneTitle = "FRONTLINE",
                                cards = localBattlefield.filter { it.row == BattlefieldRow.FRONTLINE },
                                allControllerBattlefield = localBattlefield,
                                arrowCardIds = arrowCardIds,
                                splitLandsAndOthers = false,
                                isSelectionHighlight = isSelectionModeActive,
                                cardHeight = 70.dp,
                                onTapCard = ::tapLocalCard,
                                onLongPressCard = ::inspectLocalCard,
                                onCardPositioned = ::updateTargetBounds,
                                rootCoordinatesProvider = { rootBoxCoordinates },
                                onStartArrowDrag = ::startArrowDrag,
                                onUpdateArrowDrag = { pos -> dragArrowEndOffset = pos },
                                onEndArrowDrag = { sourceId, endPos -> finishArrowDrag(sourceId, endPos, true) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )

                            PlaymatBattlefieldLane(
                                laneTitle = "LANDS & SUPPORT",
                                cards = localBattlefield.filter { it.row == BattlefieldRow.BACKLINE },
                                allControllerBattlefield = localBattlefield,
                                arrowCardIds = arrowCardIds,
                                splitLandsAndOthers = true,
                                isSelectionHighlight = isSelectionModeActive,
                                cardHeight = 66.dp,
                                onTapCard = ::tapLocalCard,
                                onLongPressCard = ::inspectLocalCard,
                                onCardPositioned = ::updateTargetBounds,
                                rootCoordinatesProvider = { rootBoxCoordinates },
                                onStartArrowDrag = ::startArrowDrag,
                                onUpdateArrowDrag = { pos -> dragArrowEndOffset = pos },
                                onEndArrowDrag = { sourceId, endPos -> finishArrowDrag(sourceId, endPos, true) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                            }
                        }
                    }
                }

                // Drag-to-Cast Drop Zone Hint when dragging a card upward from Hand
                androidx.compose.animation.AnimatedVisibility(
                    visible = isDraggingHandCard,
                    enter = fadeIn(tween(120)),
                    exit = fadeOut(tween(120)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 128.dp)
                ) {
                    ArenaStatusPill("↑ Drag Card Upward to Play / Cast", ArenaEmerald)
                }

                // Floating Overlay Hand Dock (114.dp cards over constant playmat, right-pinned controls)
                InteractiveHandDock(
                    handCards = localHand,
                    selectedCardId = selectedHandCardId,
                    isCollapsed = practice?.handCollapsed ?: isHandCollapsed,
                    sortMode = handSortMode,
                    onToggleCollapsed = practice?.onExpandHand ?: {
                        isHandCollapsed = !isHandCollapsed
                        if (isHandCollapsed) selectedHandCardId = null
                    },
                    onOpenSpreadHand = {
                        selectedHandCardId = null
                        overlays.showSpreadHandModal = true
                    },
                    onSelectCard = { card ->
                        selectedHandCardId = if (selectedHandCardId == card.instanceId) null else card.instanceId
                    },
                    onLongPressCard = { card ->
                        selectedHandCardId = null
                        overlays.inspectSide = InspectSide.LEFT
                        overlays.inspectedCardId = card.instanceId
                    },
                    onPlayCard = { card, targetZone, enterTapped, isFaceDown, toBottom ->
                        selectedHandCardId = null
                        onDispatchAction(
                            GameAction.MoveCard(
                                instanceId = card.instanceId,
                                targetZone = targetZone,
                                enterTapped = enterTapped,
                                isFaceDown = isFaceDown,
                                toBottomOfLibrary = toBottom
                            )
                        )
                    },
                    onDragStateChanged = { dragging -> isDraggingHandCard = dragging },
                    onChangeSortMode = { handSortMode = it },
                    onMulliganSeven = {
                        selectedHandCardId = null
                        overlays.pendingConfirm = PendingConfirmation(
                            title = "Mulligan to 7?",
                            message = "Shuffle your hand back into your Library and draw a new 7-card hand?",
                            confirmLabel = "Mulligan",
                            confirmColor = ArenaGold,
                            onConfirm = {
                                onDispatchAction(GameAction.Mulligan(localPlayer.playerId, handSize = 7))
                            }
                        )
                    },
                    onDiscardRandom = {
                        selectedHandCardId = null
                        onDispatchAction(GameAction.DiscardRandom(localPlayer.playerId, count = 1))
                    },
                    onRevealSingleCard = { card ->
                        selectedHandCardId = null
                        onDispatchAction(
                            GameAction.RevealCards(
                                playerId = localPlayer.playerId,
                                cardInstanceIds = listOf(card.instanceId),
                                title = "Revealed Card from Hand"
                            )
                        )
                    },
                    onRevealHandToLog = {
                        overlays.pendingConfirm = PendingConfirmation(
                            title = "Reveal Entire Hand?",
                            message = "Reveal all ${localHand.size} card(s) in your hand to all players?",
                            confirmLabel = "Reveal Hand",
                            confirmColor = ArenaCyan,
                            onConfirm = {
                                onDispatchAction(
                                    GameAction.RevealCards(
                                        playerId = localPlayer.playerId,
                                        cardInstanceIds = localHand.map { it.instanceId },
                                        title = "Revealed Hand"
                                    )
                                )
                            }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                )
            }

            // 3. Right-Hand Arena Command Hub
            RightCommandHub(
                player = localPlayer,
                allPlayers = matchState.players,
                turnNumber = matchState.turnNumber,
                activePlayerId = matchState.activePlayerId,
                topLibraryCard = localLibrary.firstOrNull(),
                libraryCount = localLibrary.size,
                graveyardCount = matchState.cardsInZone(localPlayer.playerId, GameZone.GRAVEYARD).size,
                exileCount = matchState.cardsInZone(localPlayer.playerId, GameZone.EXILE).size,
                commandCount = matchState.cardsInZone(localPlayer.playerId, GameZone.COMMAND).size,
                sideboardCount = matchState.cardsInZone(localPlayer.playerId, GameZone.SIDEBOARD).size,
                actionLogCount = matchState.actionLog.size,
                canUndo = canUndo && matchState.canPlayerUndo(localPlayer.playerId, isMultiplayer),
                isMultiplayer = isMultiplayer,
                isGuestPeer = isGuestPeer,
                canControlPhases = canAdvancePhases,
                isTargetSelectionActive = overlays.pendingTargetSourceCard != null,
                onUndo = onUndo,
                unreadChatCount = unreadChatCount,
                onOpenChat = { showMatchChatModal = true },
                onOpenTokenCreator = { overlays.showTokenCreatorForPlayerId = localPlayer.playerId },
                onOpenDiceRoller = { overlays.activeMatchToolsTab = MatchToolsTab.DICE },
                onOpenActionLog = { overlays.activeMatchToolsTab = MatchToolsTab.LOG },
                onOpenThemePicker = { overlays.showThemePickerModal = true },
                onOpenHelp = {
                    if (showFirstMatchQuickTip) onDismissFirstMatchQuickTip()
                    overlays.showHelpModal = true
                },
                onSetStartingPlayer = { startingPlayerId ->
                    onDispatchAction(GameAction.SetActiveStartingPlayer(startingPlayerId))
                },
                onReturnToRoom = {
                    overlays.pendingConfirm = PendingConfirmation(
                        title = "Return All Players to Room?",
                        message = "Bring everyone back to the Post-Match Game Room to swap decks, sideboard, or adjust rules?",
                        confirmLabel = "Return to Room",
                        confirmColor = ArenaCyan,
                        onConfirm = onReturnToRoom
                    )
                },
                onRestartMatch = {
                    overlays.pendingConfirm = PendingConfirmation(
                        title = "Start New Game / Rematch?",
                        message = "Reset the board, life totals, and shuffle decks for a fresh match?",
                        confirmLabel = "Start Rematch",
                        confirmColor = ArenaGold,
                        onConfirm = onRestartMatch
                    )
                },
                onRequestSync = onRequestSync,
                onConcedeToLog = {
                    overlays.pendingConfirm = PendingConfirmation(
                        title = "Concede the Match?",
                        message = "Are you sure you want to concede this game?",
                        confirmLabel = "Concede",
                        confirmColor = ArenaCrimson,
                        onConfirm = {
                            onDispatchAction(GameAction.ConcedePlayer(playerId = localPlayer.playerId))
                        }
                    )
                },
                onExitToHome = { requestExitToHome() },
                onLifeBadgePositioned = { coords ->
                    updateTargetBounds("PLAYER_${localPlayer.playerId}", coords)
                },
                onLifeBadgeTapped = {
                    if (!handleInteractiveSelection("PLAYER_${localPlayer.playerId}")) {
                        overlays.showCountersModalForPlayerId = localPlayer.playerId
                    }
                },
                onLifeDelta = { delta ->
                    if (!handleInteractiveSelection("PLAYER_${localPlayer.playerId}")) {
                        onDispatchAction(GameAction.UpdateLife(localPlayer.playerId, delta))
                    }
                },
                onOpenCountersModal = { overlays.showCountersModalForPlayerId = localPlayer.playerId },
                onManaDelta = { symbol, delta ->
                    onDispatchAction(GameAction.UpdateManaPool(localPlayer.playerId, symbol = symbol, delta = delta))
                },
                onClearManaPool = {
                    onDispatchAction(GameAction.UpdateManaPool(localPlayer.playerId, clearAll = true))
                },
                onToggleManaPoolLock = {
                    onDispatchAction(GameAction.UpdateManaPool(localPlayer.playerId, toggleLock = true))
                },
                onUntapAll = { onDispatchAction(GameAction.UntapAll(localPlayer.playerId)) },
                onNextStep = {
                    if (canAdvancePhases) {
                        onDispatchAction(GameAction.AdvancePhase(passTurn = false))
                    }
                },
                onSendPriorityAlert = {
                    onDispatchAction(
                        GameAction.SendPriorityAlert(
                            playerId = localPlayer.playerId,
                            message = "Holds priority / In response!"
                        )
                    )
                },
                onDrawOne = { onDispatchAction(GameAction.DrawCard(localPlayer.playerId, 1)) },
                onOpenDrawMillModal = { overlays.showDrawMillModalForPlayerId = localPlayer.playerId },
                onSearchLibrary = { overlays.zoneBrowserTarget = localPlayer.playerId to GameZone.LIBRARY },
                onScryTop = { overlays.scryPromptPlayerId = localPlayer.playerId },
                onToggleRevealTopCard = {
                    onDispatchAction(
                        GameAction.UpdatePlayerCounters(
                            playerId = localPlayer.playerId,
                            toggleRevealTopOfLibrary = true
                        )
                    )
                },
                onShuffle = { onDispatchAction(GameAction.ShuffleLibrary(localPlayer.playerId)) },
                onMillOne = { onDispatchAction(GameAction.ScryMillTop(localPlayer.playerId, millCount = 1)) },
                onInspectTopLibraryCard = { topCard ->
                    overlays.inspectSide = InspectSide.LEFT
                    overlays.inspectedCardId = topCard.instanceId
                },
                onOpenZoneBrowser = { zone -> overlays.zoneBrowserTarget = localPlayer.playerId to zone }
            )
        }

        TabletopBanners(
            overlays = overlays,
            matchState = matchState,
            localPlayer = localPlayer,
            isMultiplayer = isMultiplayer,
            isGuestPeer = isGuestPeer,
            isPodMode = isPodMode,
            awayPlayers = awayPlayers,
            awayBannerSignature = awayBannerSignature,
            isHostCurrentlyAway = isHostCurrentlyAway,
            showFirstMatchQuickTip = showFirstMatchQuickTip,
            onDismissFirstMatchQuickTip = onDismissFirstMatchQuickTip,
            effectiveArrowColor = ::effectiveArrowColor,
            onChooseArrowColor = ::chooseArrowColor,
            onDispatchAction = onDispatchAction,
            onRequestSync = onRequestSync,
            onRestartMatch = onRestartMatch,
            onReturnToRoom = onReturnToRoom,
            requestExitToHome = ::requestExitToHome
        )

        // Upgraded LIFO Stack Drawer when spells/abilities are on the Stack
        if (stackCards.isNotEmpty()) {
            StackOverlayDrawer(
                stackCards = stackCards,
                viewerPlayerId = localPlayer.playerId,
                isMultiplayer = isMultiplayer,
                onCardPositioned = { cardId, coords -> updateTargetBounds(cardId, coords) },
                onResolveSmart = { card ->
                    val dest = if (card.isPermanentCard()) GameZone.BATTLEFIELD else GameZone.GRAVEYARD
                    onDispatchAction(GameAction.MoveCard(instanceId = card.instanceId, targetZone = dest))
                },
                onMoveCard = { card, zone ->
                    onDispatchAction(GameAction.MoveCard(instanceId = card.instanceId, targetZone = zone))
                },
                onCloneStackCard = { card ->
                    onDispatchAction(
                        GameAction.CloneCard(
                            sourceCardId = card.instanceId,
                            newInstanceId = UUID.randomUUID().toString(),
                            controllerId = localPlayer.playerId
                        )
                    )
                },
                onTargetFromStackCard = { card ->
                    overlays.pendingTargetSourceCard = card
                },
                onInspectCard = { card ->
                    if (!handleInteractiveSelection(card.instanceId)) {
                        overlays.inspectSide = InspectSide.LEFT
                        overlays.inspectedCardId = card.instanceId
                    }
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 154.dp)
            )
        }

        // Cockatrice Curved Targeting Arrows Overlay (Cross-Seat Aware while Zooming In/Out!)
        TargetingArrowsCanvasOverlay(
            arrows = matchState.arrows,
            targetBoundsInRoot = targetBoundsInRoot,
            visibleCardIds = visibleCardIds,
            cardControllerById = cardControllerById,
            activeDragSourceId = dragArrowSourceId,
            activeDragEndOffset = dragArrowEndOffset,
            activeDragColor = Color(effectiveArrowColor()),
            modifier = Modifier.fillMaxSize()
        )

        TabletopInspector(
            overlays = overlays,
            handSpread = handSpread,
            matchState = matchState,
            inspectedCard = inspectedCard,
            localPlayer = localPlayer,
            isMultiplayer = isMultiplayer,
            arrowCardIds = arrowCardIds,
            siblingCardsForField = ::siblingCardsForField,
            onDispatchAction = onDispatchAction,
            onSpawnLinkedToken = onSpawnLinkedToken
        )

        TabletopPresence(
            overlays = overlays,
            matchState = matchState,
            localPlayer = localPlayer,
            isMultiplayer = isMultiplayer,
            isGuestPeer = isGuestPeer,
            hostSeatId = hostSeatId,
            readElapsedSeconds = readElapsedSeconds,
            presentPlayerIds = presentPlayerIds,
            onOpenMultiplayerLobby = onOpenMultiplayerLobby,
            onRequestSync = onRequestSync
        )
    }

    // --- Modals ---

    overlays.zoneBrowserTarget?.let { (zonePlayerId, zone) ->
        val isBlockedHiddenOpponentZone = isMultiplayer &&
            zonePlayerId != localPlayer.playerId &&
            (zone == GameZone.HAND || zone == GameZone.LIBRARY || zone == GameZone.SIDEBOARD)

        if (isBlockedHiddenOpponentZone) {
            overlays.zoneBrowserTarget = null
        } else {
            val ownerName = matchState.playerById(zonePlayerId)?.name ?: "Player"
            val readOnly = isMultiplayer && zonePlayerId != localPlayer.playerId
            ZoneBrowserModal(
                ownerName = ownerName,
                zone = zone,
                cards = matchState.cardsInZone(zonePlayerId, zone),
                viewerPlayerId = localPlayer.playerId,
                isMultiplayer = isMultiplayer,
                readOnly = readOnly,
                onDismiss = { shouldShuffleOnClose ->
                    if (shouldShuffleOnClose && !readOnly) {
                        onDispatchAction(GameAction.ShuffleLibrary(zonePlayerId))
                    }
                    overlays.zoneBrowserTarget = null
                },
                onMoveCard = { card, destinationZone, enterTapped, shuffleImmediately ->
                    if (shuffleImmediately) {
                        onDispatchAction(
                            GameAction.MoveCardAndShuffle(
                                cardId = card.instanceId,
                                targetZone = destinationZone,
                                enterTapped = enterTapped
                            )
                        )
                    } else {
                        onDispatchAction(
                            GameAction.MoveCard(
                                instanceId = card.instanceId,
                                targetZone = destinationZone,
                                enterTapped = enterTapped
                            )
                        )
                    }
                },
                onInspectCard = { card ->
                    overlays.zoneBrowserTarget = null
                    overlays.inspectSide = if (zonePlayerId == localPlayer.playerId) InspectSide.LEFT else InspectSide.RIGHT
                    overlays.inspectedCardId = card.instanceId
                }
            )
        }
    }

    overlays.showTokenCreatorForPlayerId?.let { defaultSeatId ->
        val allowedPlayers = if (isMultiplayer) listOf(localPlayer) else matchState.players
        TokenCreatorModal(
            players = allowedPlayers,
            defaultControllerId = if (isMultiplayer) localPlayer.playerId else defaultSeatId,
            onSearchTokens = onSearchTokens,
            onSpawnOracleToken = onSpawnOracleToken,
            onCreateTokens = onSpawnCustomTokens,
            onDismiss = { overlays.showTokenCreatorForPlayerId = null }
        )
    }

    TabletopZoneDialogs(
        overlays = overlays,
        matchState = matchState,
        localPlayer = localPlayer,
        isMultiplayer = isMultiplayer,
        onDispatchAction = onDispatchAction
    )

    overlays.activeMatchToolsTab?.let { tab ->
        MatchToolsAndLogModal(
            selectedTab = tab,
            onSelectTab = { overlays.activeMatchToolsTab = it },
            localPlayer = localPlayer,
            opponentPlayer = opponentPlayer,
            allPlayers = matchState.players,
            isMultiplayer = isMultiplayer,
            readElapsedSeconds = readElapsedSeconds,
            actionLog = matchState.actionLog,
            onRollDie = { playerId, sides ->
                val result = Random.nextInt(1, sides + 1)
                onDispatchAction(GameAction.RollDie(playerId = playerId, sides = sides, result = result))
            },
            onInspectLoggedCard = { cardRef ->
                val live = matchState.cards.firstOrNull {
                    it.instanceId == cardRef.instanceId &&
                        it.canViewerSeeIdentity(localPlayer.playerId, isMultiplayer)
                }
                overlays.inspectedLogCardPreview = live ?: cardRef.toPreviewCardInstance()
            },
            onExitToHome = {
                overlays.activeMatchToolsTab = null
                requestExitToHome()
            },
            onDismiss = { overlays.activeMatchToolsTab = null }
        )
    }

    if (showMatchChatModal) {
        MatchChatModal(
            chatMessages = chatMessages,
            localPlayer = localPlayer,
            allPlayers = matchState.players,
            onSendMessage = onSendChatMessage,
            onDismiss = { showMatchChatModal = false }
        )
    }

    if (overlays.showSpreadHandModal) {
        HandSpreadModal(
            handCards = localHand,
            viewMode = handSpread.spreadHandViewMode,
            onViewModeChange = { handSpread.spreadHandViewMode = it },
            sortMode = handSortMode,
            onSortModeChange = { handSortMode = it },
            onPlayCard = { card, targetZone, enterTapped, isFaceDown, toBottom ->
                onDispatchAction(
                    GameAction.MoveCard(
                        instanceId = card.instanceId,
                        targetZone = targetZone,
                        enterTapped = enterTapped,
                        isFaceDown = isFaceDown,
                        toBottomOfLibrary = toBottom
                    )
                )
            },
            onRevealCard = { card ->
                onDispatchAction(
                    GameAction.RevealCards(
                        playerId = localPlayer.playerId,
                        cardInstanceIds = listOf(card.instanceId),
                        title = "Revealed Card from Hand"
                    )
                )
            },
            onInspectCard = { card ->
                handSpread.reopenSpreadHandOnInspectorDismiss = true
                overlays.showSpreadHandModal = false
                overlays.inspectSide = InspectSide.LEFT
                overlays.inspectedCardId = card.instanceId
            },
            onDismiss = {
                handSpread.reopenSpreadHandOnInspectorDismiss = false
                overlays.showSpreadHandModal = false
            }
        )
    }

    if (overlays.showThemePickerModal) {
        TabletopThemePickerModal(
            selectedMenuTheme = appThemeId,
            selectedTabletopTheme = tabletopThemeId,
            customThemeColors = customThemeColors,
            selectedCardSleeve = cardSleeveId,
            savedCustomThemes = savedCustomThemes,
            activeDeckThemeNotice = activeDeckThemeNotice,
            customPlaymatPath = customPlaymatPath,
            playmatDimAlpha = playmatDimAlpha,
            playmatStatusMessage = playmatStatusMessage,
            commanderBackdropUri = commanderBackdropUri,
            onSelectMenuTheme = onSelectMenuTheme,
            onSelectTabletopTheme = onSelectTabletopTheme,
            onSelectPlaymatPattern = onSelectPlaymatPattern,
            onPlaymatPatternIntensityChange = onPlaymatPatternIntensityChange,
            onSelectCardSleeve = onSelectCardSleeve,
            onUpdateCustomThemeColors = onUpdateCustomThemeColors,
            onSaveCustomThemeSlot = onSaveCustomThemeSlot,
            onDeleteCustomThemeSlot = onDeleteCustomThemeSlot,
            onPickCustomPlaymatPhoto = { customPlaymatLauncher.launch("image/*") },
            onClearCustomPlaymatPhoto = {
                onClearCustomPlaymat { msg -> playmatStatusMessage = msg }
            },
            onPlaymatDimAlphaChange = onPlaymatDimAlphaChange,
            onDismiss = { overlays.showThemePickerModal = false }
        )
    }

    TabletopCardPreviews(
        overlays = overlays,
        matchState = matchState,
        localPlayer = localPlayer,
        isMultiplayer = isMultiplayer,
        siblingCardsForField = ::siblingCardsForField,
        onDispatchAction = onDispatchAction
    )
}
