package com.omnislate.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.draw.blur
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil3.compose.AsyncImage
import com.omnislate.app.data.local.OracleCard
import com.omnislate.app.data.network.PublicDeckSummary
import com.omnislate.app.data.network.RoomChatMessage
import com.omnislate.app.game.model.BattlefieldRow
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameAction
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.MatchState
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.game.model.TargetingArrow
import com.omnislate.app.game.model.TurnPhase
import com.omnislate.app.game.model.formatMatchTimer
import kotlinx.coroutines.delay
import com.omnislate.app.ui.theme.AppThemeId
import com.omnislate.app.ui.theme.ArenaBgDark
import com.omnislate.app.ui.theme.ArenaCrimson
import com.omnislate.app.ui.theme.ArenaCrimsonContainer
import com.omnislate.app.ui.theme.ArenaCyan
import com.omnislate.app.ui.theme.ArenaCyanContainer
import com.omnislate.app.ui.theme.ArenaEmerald
import com.omnislate.app.ui.theme.ArenaEmeraldContainer
import com.omnislate.app.ui.theme.ArenaGold
import com.omnislate.app.ui.theme.ArenaGoldContainer
import com.omnislate.app.ui.theme.ArenaOnSurfaceVariantDark
import com.omnislate.app.ui.theme.ArenaOutlineDark
import com.omnislate.app.ui.theme.ArenaOutlineVariantDark
import com.omnislate.app.ui.theme.ArenaSurfaceContainerDark
import com.omnislate.app.ui.theme.ArenaSurfaceDark
import com.omnislate.app.ui.theme.ArenaSurfaceHighDark
import com.omnislate.app.ui.theme.ArenaSurfaceLowDark
import com.omnislate.app.ui.theme.ArenaCardBackView
import com.omnislate.app.ui.theme.CardSleeveId
import com.omnislate.app.ui.theme.CustomThemeEditorTarget
import com.omnislate.app.ui.theme.CustomThemePaletteConfig
import com.omnislate.app.ui.theme.LocalCardSleeveId
import com.omnislate.app.ui.theme.LocalTabletopPalette
import com.omnislate.app.ui.theme.PlaymatPattern
import com.omnislate.app.ui.theme.PlaymatPatternCanvas
import com.omnislate.app.ui.theme.SavedCustomThemeSlot
import com.omnislate.app.ui.theme.TabletopThemeId
import com.omnislate.app.ui.theme.deriveScryfallArtCropUri
import java.io.File
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private enum class InspectSide {
    LEFT,
    RIGHT
}

internal enum class HandSortMode(val label: String) {
    DRAWN("As Drawn"),
    MANA("Mana Value"),
    TYPE("Card Type"),
    NAME("Name")
}

private data class PendingConfirmation(
    val title: String,
    val message: String,
    val confirmLabel: String,
    val confirmColor: Color = ArenaCrimson,
    val onConfirm: () -> Unit
)

internal data class BattlefieldVisualGroup(
    val primaryCard: CardInstance,
    val stackedCards: List<CardInstance>,
    val attachedCards: List<CardInstance>
) {
    val stackCount: Int get() = stackedCards.size
}

internal fun CardInstance.isLandCard(): Boolean {
    return !isFaceDown && typeLine.contains("Land", ignoreCase = true)
}

internal fun CardInstance.isPermanentCard(): Boolean {
    val lower = typeLine.lowercase()
    return lower.contains("land") ||
        lower.contains("creature") ||
        lower.contains("artifact") ||
        lower.contains("enchantment") ||
        lower.contains("planeswalker") ||
        lower.contains("battle")
}

internal fun partitionBacklineCards(
    cards: List<CardInstance>
): Pair<List<CardInstance>, List<CardInstance>> {
    val (lands, others) = cards.partition { it.isLandCard() }
    return lands.sortedWith(
        compareBy<CardInstance>({ if (it.isFaceDown) it.instanceId else it.name.lowercase() }, { it.isTapped })
    ) to others.sortedWith(
        compareBy<CardInstance>({ if (it.isFaceDown) it.instanceId else it.name.lowercase() }, { it.isTapped })
    )
}

/**
 * Groups identical basic/unmodified lands and identical unmodified tokens into compact Cockatrice stacks,
 * and nests Aura/Equipment cards (`attachedToCardId`) underneath their host permanent.
 *
 * Untapped stacks ALWAYS precede tapped stacks for the same card so tapping stacked lands keeps
 * the remaining untapped stack pinned in the exact tap spot while tapped lands slide over.
 */
internal fun groupBattlefieldCards(
    laneCards: List<CardInstance>,
    allControllerBattlefield: List<CardInstance>,
    arrowCardIds: Set<String>
): List<BattlefieldVisualGroup> {
    val controllerIds = allControllerBattlefield.map { it.instanceId }.toSet()
    val attachmentsByHost = allControllerBattlefield
        .filter { it.attachedToCardId != null && it.attachedToCardId in controllerIds }
        .groupBy { it.attachedToCardId!! }

    // Exclude cards that are currently tucked under a valid host permanent on the board
    val rootCards = laneCards.filter { card ->
        card.attachedToCardId == null || card.attachedToCardId !in controllerIds
    }

    fun canStack(card: CardInstance): Boolean {
        if (card.instanceId in arrowCardIds) return false
        if (attachmentsByHost[card.instanceId]?.isNotEmpty() == true) return false
        if (card.counters.isNotEmpty()) return false
        if (card.powerMod != 0 || card.toughnessMod != 0) return false
        if (!card.annotation.isNullOrBlank()) return false
        if (card.doesNotUntap || card.isFaceDown) return false
        return card.isLandCard() || card.isToken
    }

    val result = mutableListOf<BattlefieldVisualGroup>()
    // Preserve first-seen base card order while keeping untapped cards before tapped cards per base key
    val stackPairs = LinkedHashMap<String, Pair<MutableList<CardInstance>, MutableList<CardInstance>>>()

    for (card in rootCards) {
        if (canStack(card)) {
            val baseKey = "${card.name.lowercase()}|${card.isToken}|${card.power}|${card.toughness}|${card.isTransformed}"
            val pair = stackPairs.getOrPut(baseKey) { mutableListOf<CardInstance>() to mutableListOf<CardInstance>() }
            if (card.isTapped) {
                pair.second.add(card)
            } else {
                pair.first.add(card)
            }
        } else {
            result.add(
                BattlefieldVisualGroup(
                    primaryCard = card,
                    stackedCards = listOf(card),
                    attachedCards = attachmentsByHost[card.instanceId].orEmpty()
                )
            )
        }
    }

    for ((_, pair) in stackPairs) {
        val (untapped, tapped) = pair
        if (untapped.isNotEmpty()) {
            result.add(
                BattlefieldVisualGroup(
                    primaryCard = untapped.first(),
                    stackedCards = untapped,
                    attachedCards = emptyList()
                )
            )
        }
        if (tapped.isNotEmpty()) {
            result.add(
                BattlefieldVisualGroup(
                    primaryCard = tapped.first(),
                    stackedCards = tapped,
                    attachedCards = emptyList()
                )
            )
        }
    }

    return result
}

private val ARROW_COLOR_PRESETS = listOf(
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
    matchElapsedSeconds: Long = matchState.elapsedMatchSeconds,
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
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, matchState.matchId) {
        val isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        onTabletopPresenceChanged(isResumed)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    onTabletopPresenceChanged(true)
                    if (isGuestPeer) {
                        onRequestSync()
                    }
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    onTabletopPresenceChanged(false)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            onTabletopPresenceChanged(false)
        }
    }

    DisposableEffect(context, view, keepScreenOn) {
        val activity = context.findActivity()
        val previousOrientation = activity?.requestedOrientation
            ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        val window = activity?.window
        if (keepScreenOn) {
            window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        val insetsController = if (window != null) {
            WindowCompat.getInsetsController(window, view)
        } else {
            null
        }
        insetsController?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = previousOrientation
        }
    }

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

    // UI Overlay & Modal states
    var inspectedCardId by remember { mutableStateOf<String?>(null) }
    var inspectSide by remember { mutableStateOf(InspectSide.LEFT) }
    var selectedHandCardId by remember { mutableStateOf<String?>(null) }
    var isHandCollapsed by remember { mutableStateOf(false) }
    var showSpreadHandModal by remember { mutableStateOf(false) }
    var spreadHandViewMode by remember(matchState.matchId) { mutableStateOf(HandSpreadViewMode.GRID) }
    var reopenSpreadHandOnInspectorDismiss by remember(matchState.matchId) { mutableStateOf(false) }
    var handSortMode by remember { mutableStateOf(HandSortMode.DRAWN) }
    var isDraggingHandCard by remember { mutableStateOf(false) }

    var zoneBrowserTarget by remember { mutableStateOf<Pair<String, GameZone>?>(null) }
    var showCountersModalForPlayerId by remember { mutableStateOf<String?>(null) }
    var scryPromptPlayerId by remember { mutableStateOf<String?>(null) }
    var activeScrySession by remember { mutableStateOf<Triple<String, Int, List<String>>?>(null) }
    var showDrawMillModalForPlayerId by remember { mutableStateOf<String?>(null) }
    var showTokenCreatorForPlayerId by remember { mutableStateOf<String?>(null) }
    var readCardTarget by remember { mutableStateOf<CardInstance?>(null) }
    var inspectedLogCardPreview by remember { mutableStateOf<CardInstance?>(null) }
    var activeMatchToolsTab by remember { mutableStateOf<MatchToolsTab?>(null) }
    var showThemePickerModal by remember { mutableStateOf(false) }
    var showHelpModal by remember { mutableStateOf(false) }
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
    var pendingConfirm by remember { mutableStateOf<PendingConfirmation?>(null) }
    var dismissedConcedeSignature by remember { mutableStateOf<String?>(null) }

    // Cockatrice Targeting Arrow & Attachment Selection states
    var pendingTargetSourceCard by remember { mutableStateOf<CardInstance?>(null) }
    var pendingAttachSourceCard by remember { mutableStateOf<CardInstance?>(null) }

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
    var dismissedAwayBannerSignature by remember { mutableStateOf<String?>(null) }
    var showPresenceDialog by remember { mutableStateOf(false) }

    // Keep background sync gently ticking only while a Guest sees the Host is away so
    // any moves made while Host was off-screen sync immediately upon Host return.
    LaunchedEffect(isHostCurrentlyAway, isGuestPeer) {
        while (isHostCurrentlyAway && isGuestPeer) {
            delay(3_500L)
            onRequestSync()
        }
    }

    fun requestExitToHome() {
        pendingConfirm = PendingConfirmation(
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
        val attachSource = pendingAttachSourceCard
        if (attachSource != null) {
            if (!targetId.startsWith("PLAYER_") && attachSource.instanceId != targetId) {
                onDispatchAction(
                    GameAction.AttachCard(
                        sourceCardId = attachSource.instanceId,
                        targetCardId = targetId
                    )
                )
            }
            pendingAttachSourceCard = null
            return true
        }

        val arrowSource = pendingTargetSourceCard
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
            pendingTargetSourceCard = null
            return true
        }
        return false
    }

    val arrowCardIds = remember(matchState.arrows) {
        buildSet {
            matchState.arrows.forEach {
                add(it.sourceCardId)
                add(it.targetId)
            }
        }
    }

    val inspectedCard = remember(matchState.cards, inspectedCardId) {
        matchState.cards.firstOrNull { it.instanceId == inspectedCardId }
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
        val scrySession = activeScrySession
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

    val isSelectionModeActive = pendingTargetSourceCard != null || pendingAttachSourceCard != null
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
        // Full-bleed Playmat Texture or Commander Art / Custom Photo Backdrop
        if (tabletopThemeId == TabletopThemeId.COMMANDER_ART && !commanderBackdropUri.isNullOrBlank()) {
            val scryfallArtCropUri = remember(commanderBackdropUri) {
                deriveScryfallArtCropUri(commanderBackdropUri)
            }
            var artCropFailed by remember(commanderBackdropUri) { mutableStateOf(false) }
            val usePureArtCrop = scryfallArtCropUri != null && !artCropFailed

            if (usePureArtCrop) {
                AsyncImage(
                    model = scryfallArtCropUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = BiasAlignment(0f, -0.35f),
                    onError = { artCropFailed = true },
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(2.dp)
                )
            } else {
                // Offline / non-Scryfall fallback: zoom directly into the MTG card's upper artwork window
                AsyncImage(
                    model = commanderBackdropUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = BiasAlignment(0f, -0.68f),
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.38f
                            scaleY = 1.38f
                        }
                        .blur(2.dp)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = playmatDimAlpha.coerceIn(0.25f, 0.88f)))
            )
        } else if (tabletopThemeId == TabletopThemeId.CUSTOM_IMAGE && customPlaymatFile != null) {
            AsyncImage(
                model = customPlaymatFile,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = playmatDimAlpha.coerceIn(0.25f, 0.88f)))
            )
        }
        // Procedural texture overlay (draws when preset has a pattern OR user picked an explicit override)
        PlaymatPatternCanvas(
            palette = tabletopPalette,
            modifier = Modifier.fillMaxSize()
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
                matchElapsedSeconds = matchElapsedSeconds,
                currentPhase = matchState.currentPhase,
                isLocalPlayerTurn = matchState.activePlayerId == localPlayer.playerId,
                canControlPhases = canAdvancePhases,
                activePlayerShortName = if (isPodMode) activeTurnSeat?.name else null,
                activePlayerSeatColor = if (isPodMode && activeTurnSeat != null) {
                    seatAccentColor(activeTurnSeat.seatColorIndex)
                } else {
                    null
                },
                onOpenActionLog = { activeMatchToolsTab = MatchToolsTab.LOG },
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
                                    isTargetSelectionActive = pendingTargetSourceCard != null,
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
                                            showCountersModalForPlayerId = opp.playerId
                                        }
                                    },
                                    onLifeDelta = { delta ->
                                        if (!handleInteractiveSelection("PLAYER_${opp.playerId}") && !isMultiplayer) {
                                            onDispatchAction(GameAction.UpdateLife(opp.playerId, delta))
                                        }
                                    },
                                    onOpenCountersModal = { showCountersModalForPlayerId = opp.playerId },
                                    onInspectRevealedTopCard = { revealedTop ->
                                        inspectSide = InspectSide.RIGHT
                                        inspectedCardId = revealedTop.instanceId
                                    },
                                    onOpenZone = { zone ->
                                        val isPublicZone = zone == GameZone.GRAVEYARD ||
                                            zone == GameZone.EXILE ||
                                            zone == GameZone.COMMAND
                                        if (!isMultiplayer || isPublicZone) {
                                            zoneBrowserTarget = opp.playerId to zone
                                        }
                                    },
                                    onTapCard = { card ->
                                        if (!handleInteractiveSelection(card.instanceId)) {
                                            if (!isMultiplayer || card.controllerId == localPlayer.playerId) {
                                                onDispatchAction(GameAction.TapCard(card.instanceId))
                                            } else {
                                                inspectSide = InspectSide.RIGHT
                                                inspectedCardId = card.instanceId
                                            }
                                        }
                                    },
                                    onLongPressCard = { card ->
                                        inspectSide = InspectSide.RIGHT
                                        inspectedCardId = card.instanceId
                                    },
                                    onCardPositioned = { id, coords -> updateTargetBounds(id, coords) },
                                    rootCoordinatesProvider = { rootBoxCoordinates },
                                    onStartArrowDrag = { id, start ->
                                        if (!isMultiplayer) {
                                            dragArrowSourceId = id
                                            dragArrowEndOffset = start
                                        }
                                    },
                                    onUpdateArrowDrag = { pos ->
                                        if (!isMultiplayer) dragArrowEndOffset = pos
                                    },
                                    onEndArrowDrag = { sourceId, endPos ->
                                        if (!isMultiplayer) {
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
                                            }
                                        }
                                        dragArrowSourceId = null
                                        dragArrowEndOffset = null
                                    },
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
                                isTargetSelectionActive = pendingTargetSourceCard != null,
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
                            onAwayBadgeTapped = { showPresenceDialog = true },
                            topLibraryCard = opponentLibrary.firstOrNull()?.takeIf { opponentPlayer.revealTopOfLibrary },
                            commandCount = zoneCards(opponentPlayer.playerId, GameZone.COMMAND).size,
                            libraryCount = opponentLibrary.size,
                            handCount = zoneCards(opponentPlayer.playerId, GameZone.HAND).size,
                            graveyardCount = zoneCards(opponentPlayer.playerId, GameZone.GRAVEYARD).size,
                            exileCount = zoneCards(opponentPlayer.playerId, GameZone.EXILE).size,
                            isTargetSelectionActive = pendingTargetSourceCard != null,
                            onSelectOpponent = { focusedOpponentId = it.playerId },
                            onLifeBadgePositioned = { coords ->
                                updateTargetBounds("PLAYER_${opponentPlayer.playerId}", coords)
                            },
                            onLifeBadgeTapped = {
                                if (!handleInteractiveSelection("PLAYER_${opponentPlayer.playerId}")) {
                                    showCountersModalForPlayerId = opponentPlayer.playerId
                                }
                            },
                            onLifeDelta = { delta ->
                                if (!handleInteractiveSelection("PLAYER_${opponentPlayer.playerId}") && !isMultiplayer) {
                                    onDispatchAction(GameAction.UpdateLife(opponentPlayer.playerId, delta))
                                }
                            },
                            onOpenCountersModal = { showCountersModalForPlayerId = opponentPlayer.playerId },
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
                                    showTokenCreatorForPlayerId = opponentPlayer.playerId
                                }
                            },
                            onInspectRevealedTopCard = { revealedTop ->
                                inspectSide = InspectSide.RIGHT
                                inspectedCardId = revealedTop.instanceId
                            },
                            onOpenZone = { zone ->
                                val isPublicZone = zone == GameZone.GRAVEYARD ||
                                    zone == GameZone.EXILE ||
                                    zone == GameZone.COMMAND
                                if (!isMultiplayer || isPublicZone) {
                                    zoneBrowserTarget = opponentPlayer.playerId to zone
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
                                    onTapCard = { card ->
                                        if (!handleInteractiveSelection(card.instanceId)) {
                                            if (!isMultiplayer || card.controllerId == localPlayer.playerId) {
                                                onDispatchAction(GameAction.TapCard(card.instanceId))
                                            } else {
                                                inspectSide = InspectSide.RIGHT
                                                inspectedCardId = card.instanceId
                                            }
                                        }
                                    },
                                    onLongPressCard = { card ->
                                        inspectSide = InspectSide.RIGHT
                                        inspectedCardId = card.instanceId
                                    },
                                    onCardPositioned = { id, coords -> updateTargetBounds(id, coords) },
                                    rootCoordinatesProvider = { rootBoxCoordinates },
                                    onStartArrowDrag = { id, start ->
                                        if (!isMultiplayer) {
                                            dragArrowSourceId = id
                                            dragArrowEndOffset = start
                                        }
                                    },
                                    onUpdateArrowDrag = { pos ->
                                        if (!isMultiplayer) dragArrowEndOffset = pos
                                    },
                                    onEndArrowDrag = { sourceId, endPos ->
                                        if (!isMultiplayer) {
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
                                            }
                                        }
                                        dragArrowSourceId = null
                                        dragArrowEndOffset = null
                                    },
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
                                    onTapCard = { card ->
                                        if (!handleInteractiveSelection(card.instanceId)) {
                                            if (!isMultiplayer || card.controllerId == localPlayer.playerId) {
                                                onDispatchAction(GameAction.TapCard(card.instanceId))
                                            } else {
                                                inspectSide = InspectSide.RIGHT
                                                inspectedCardId = card.instanceId
                                            }
                                        }
                                    },
                                    onLongPressCard = { card ->
                                        inspectSide = InspectSide.RIGHT
                                        inspectedCardId = card.instanceId
                                    },
                                    onCardPositioned = { id, coords -> updateTargetBounds(id, coords) },
                                    rootCoordinatesProvider = { rootBoxCoordinates },
                                    onStartArrowDrag = { id, start ->
                                        if (!isMultiplayer) {
                                            dragArrowSourceId = id
                                            dragArrowEndOffset = start
                                        }
                                    },
                                    onUpdateArrowDrag = { pos ->
                                        if (!isMultiplayer) dragArrowEndOffset = pos
                                    },
                                    onEndArrowDrag = { sourceId, endPos ->
                                        if (!isMultiplayer) {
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
                                            }
                                        }
                                        dragArrowSourceId = null
                                        dragArrowEndOffset = null
                                    },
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
                        onSelectArrowColor = {
                            hasManualArrowColor = true
                            selectedArrowColorHex = it
                        },
                        onClearArrows = { onDispatchAction(GameAction.ClearAllArrows()) },
                        onOpenLog = { activeMatchToolsTab = MatchToolsTab.LOG }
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
                                onTapCard = { card ->
                                    if (!handleInteractiveSelection(card.instanceId)) {
                                        onDispatchAction(GameAction.TapCard(card.instanceId))
                                    }
                                },
                                onLongPressCard = { card ->
                                    inspectSide = InspectSide.LEFT
                                    inspectedCardId = card.instanceId
                                },
                                onCardPositioned = { id, coords -> updateTargetBounds(id, coords) },
                                rootCoordinatesProvider = { rootBoxCoordinates },
                                onStartArrowDrag = { id, start ->
                                    dragArrowSourceId = id
                                    dragArrowEndOffset = start
                                },
                                onUpdateArrowDrag = { pos -> dragArrowEndOffset = pos },
                                onEndArrowDrag = { sourceId, endPos ->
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
                                    }
                                    dragArrowSourceId = null
                                    dragArrowEndOffset = null
                                },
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
                                onTapCard = { card ->
                                    if (!handleInteractiveSelection(card.instanceId)) {
                                        onDispatchAction(GameAction.TapCard(card.instanceId))
                                    }
                                },
                                onLongPressCard = { card ->
                                    inspectSide = InspectSide.LEFT
                                    inspectedCardId = card.instanceId
                                },
                                onCardPositioned = { id, coords -> updateTargetBounds(id, coords) },
                                rootCoordinatesProvider = { rootBoxCoordinates },
                                onStartArrowDrag = { id, start ->
                                    dragArrowSourceId = id
                                    dragArrowEndOffset = start
                                },
                                onUpdateArrowDrag = { pos -> dragArrowEndOffset = pos },
                                onEndArrowDrag = { sourceId, endPos ->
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
                                    }
                                    dragArrowSourceId = null
                                    dragArrowEndOffset = null
                                },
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
                    isCollapsed = isHandCollapsed,
                    sortMode = handSortMode,
                    onToggleCollapsed = {
                        isHandCollapsed = !isHandCollapsed
                        if (isHandCollapsed) selectedHandCardId = null
                    },
                    onOpenSpreadHand = {
                        selectedHandCardId = null
                        showSpreadHandModal = true
                    },
                    onSelectCard = { card ->
                        selectedHandCardId = if (selectedHandCardId == card.instanceId) null else card.instanceId
                    },
                    onLongPressCard = { card ->
                        selectedHandCardId = null
                        inspectSide = InspectSide.LEFT
                        inspectedCardId = card.instanceId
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
                        pendingConfirm = PendingConfirmation(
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
                        pendingConfirm = PendingConfirmation(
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
                isTargetSelectionActive = pendingTargetSourceCard != null,
                onUndo = onUndo,
                unreadChatCount = unreadChatCount,
                onOpenChat = { showMatchChatModal = true },
                onOpenTokenCreator = { showTokenCreatorForPlayerId = localPlayer.playerId },
                onOpenDiceRoller = { activeMatchToolsTab = MatchToolsTab.DICE },
                onOpenActionLog = { activeMatchToolsTab = MatchToolsTab.LOG },
                onOpenThemePicker = { showThemePickerModal = true },
                onOpenHelp = {
                    if (showFirstMatchQuickTip) onDismissFirstMatchQuickTip()
                    showHelpModal = true
                },
                onSetStartingPlayer = { startingPlayerId ->
                    onDispatchAction(GameAction.SetActiveStartingPlayer(startingPlayerId))
                },
                onReturnToRoom = {
                    pendingConfirm = PendingConfirmation(
                        title = "Return All Players to Room?",
                        message = "Bring everyone back to the Post-Match Game Room to swap decks, sideboard, or adjust rules?",
                        confirmLabel = "Return to Room",
                        confirmColor = ArenaCyan,
                        onConfirm = onReturnToRoom
                    )
                },
                onRestartMatch = {
                    pendingConfirm = PendingConfirmation(
                        title = "Start New Game / Rematch?",
                        message = "Reset the board, life totals, and shuffle decks for a fresh match?",
                        confirmLabel = "Start Rematch",
                        confirmColor = ArenaGold,
                        onConfirm = onRestartMatch
                    )
                },
                onRequestSync = onRequestSync,
                onConcedeToLog = {
                    pendingConfirm = PendingConfirmation(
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
                        showCountersModalForPlayerId = localPlayer.playerId
                    }
                },
                onLifeDelta = { delta ->
                    if (!handleInteractiveSelection("PLAYER_${localPlayer.playerId}")) {
                        onDispatchAction(GameAction.UpdateLife(localPlayer.playerId, delta))
                    }
                },
                onOpenCountersModal = { showCountersModalForPlayerId = localPlayer.playerId },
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
                onOpenDrawMillModal = { showDrawMillModalForPlayerId = localPlayer.playerId },
                onSearchLibrary = { zoneBrowserTarget = localPlayer.playerId to GameZone.LIBRARY },
                onScryTop = { scryPromptPlayerId = localPlayer.playerId },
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
                    inspectSide = InspectSide.LEFT
                    inspectedCardId = topCard.instanceId
                },
                onOpenZoneBrowser = { zone -> zoneBrowserTarget = localPlayer.playerId to zone }
            )
        }

        // Top-Center Banners Stack: Targeting/Attach, Concurrent Priority Responses, Control Requests, Concede/Victory
        val activeTargetSource = pendingTargetSourceCard
        val activeAttachSource = pendingAttachSourceCard
        val activePriorityAlerts = remember(matchState.activePriorityAlerts, matchState.activePriorityAlert) {
            matchState.effectivePriorityAlerts()
        }
        val activeControlRequests = remember(matchState.pendingControlRequests, matchState.pendingControlRequest) {
            matchState.effectiveControlRequests()
        }
        val concedeSignature = remember(matchState.matchId, matchState.concededPlayerIds) {
            if (matchState.concededPlayerIds.isEmpty()) null
            else "${matchState.matchId}:${matchState.concededPlayerIds.sorted().joinToString(",")}"
        }
        val showConcedeBanner = concedeSignature != null && concedeSignature != dismissedConcedeSignature
        val showAwayNotice = awayBannerSignature != null && awayBannerSignature != dismissedAwayBannerSignature
        val showQuickControlsTip = showFirstMatchQuickTip &&
            activeTargetSource == null &&
            activeAttachSource == null &&
            activePriorityAlerts.isEmpty() &&
            activeControlRequests.isEmpty() &&
            !showConcedeBanner &&
            !showAwayNotice

        if (activeTargetSource != null ||
            activeAttachSource != null ||
            activePriorityAlerts.isNotEmpty() ||
            activeControlRequests.isNotEmpty() ||
            showConcedeBanner ||
            showAwayNotice ||
            showQuickControlsTip
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
            ) {
                if (showQuickControlsTip) {
                    TabletopQuickControlsTipBanner(
                        onOpenControls = {
                            onDismissFirstMatchQuickTip()
                            showHelpModal = true
                        },
                        onDismiss = onDismissFirstMatchQuickTip
                    )
                }
                if (showAwayNotice && awayPlayers.isNotEmpty()) {
                    TabletopAwayNoticeBanner(
                        awayPlayers = awayPlayers,
                        isHostCurrentlyAway = isHostCurrentlyAway,
                        isGuestPeer = isGuestPeer,
                        onOpenPresence = { showPresenceDialog = true },
                        onRequestSync = onRequestSync,
                        onDismiss = { dismissedAwayBannerSignature = awayBannerSignature }
                    )
                }
                if (activeTargetSource != null || activeAttachSource != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ArenaSurfaceDark.copy(alpha = 0.96f),
                        border = BorderStroke(
                            1.5.dp,
                            if (activeAttachSource != null) ArenaCyan else Color(effectiveArrowColor())
                        ),
                        shadowElevation = 10.dp
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = if (activeAttachSource != null) ArenaIcons.Link else ArenaIcons.Target,
                                contentDescription = null,
                                tint = if (activeAttachSource != null) ArenaCyan else Color(effectiveArrowColor()),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (activeAttachSource != null) {
                                    if (isPodMode) {
                                        "Attach ${activeAttachSource.name}: Tap host • Zoom freely"
                                    } else {
                                        "Attach ${activeAttachSource.name}: Tap host permanent"
                                    }
                                } else {
                                    if (isPodMode) {
                                        "Target from ${activeTargetSource!!.name}: Tap card/Life • Zoom freely"
                                    } else {
                                        "Target from ${activeTargetSource!!.name}: Tap card or Life"
                                    }
                                },
                                fontSize = 11.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )

                            if (activeTargetSource != null) {
                                val activeColorHex = effectiveArrowColor()
                                ARROW_COLOR_PRESETS.forEach { (hex, _) ->
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(Color(hex))
                                            .border(
                                                width = if (activeColorHex == hex) 2.dp else 0.dp,
                                                color = Color.White,
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                hasManualArrowColor = true
                                                selectedArrowColorHex = hex
                                            }
                                    )
                                }
                            }

                            ArenaStatusPill(
                                text = "Cancel",
                                color = ArenaCrimson,
                                icon = ArenaIcons.Close,
                                onClick = {
                                    pendingTargetSourceCard = null
                                    pendingAttachSourceCard = null
                                }
                            )
                        }
                    }
                }

                activePriorityAlerts.forEach { priorityAlert ->
                    val senderSeat = matchState.playerById(priorityAlert.senderPlayerId)
                    val alertAccent = senderSeat?.let { seatAccentColor(it.seatColorIndex) } ?: ArenaGold
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ArenaGoldContainer.copy(alpha = 0.97f),
                        border = BorderStroke(1.5.dp, if (isPodMode) alertAccent else ArenaGold),
                        shadowElevation = 12.dp
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "⚡ ${priorityAlert.senderName}: ${priorityAlert.message}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = ArenaGold
                            )
                            ArenaStatusPill(
                                text = "Acknowledge",
                                color = ArenaCyan,
                                onClick = {
                                    onDispatchAction(
                                        GameAction.DismissPriorityAlert(
                                            alertId = priorityAlert.alertId,
                                            senderPlayerId = priorityAlert.senderPlayerId
                                        )
                                    )
                                }
                            )
                        }
                    }
                }

                activeControlRequests.forEach { controlReq ->
                    val isController = controlReq.currentControllerId == localPlayer.playerId
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ArenaSurfaceDark.copy(alpha = 0.97f),
                        border = BorderStroke(1.5.dp, ArenaCyan),
                        shadowElevation = 12.dp
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            if (isController) {
                                Text(
                                    text = "${controlReq.requesterName} requests control of ${controlReq.cardName}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                ArenaStatusPill(
                                    text = "Allow",
                                    color = ArenaEmerald,
                                    onClick = {
                                        onDispatchAction(
                                            GameAction.RespondControlRequest(
                                                responderId = localPlayer.playerId,
                                                accept = true,
                                                requestId = controlReq.requestId
                                            )
                                        )
                                    }
                                )
                                ArenaStatusPill(
                                    text = "Decline",
                                    color = ArenaCrimson,
                                    onClick = {
                                        onDispatchAction(
                                            GameAction.RespondControlRequest(
                                                responderId = localPlayer.playerId,
                                                accept = false,
                                                requestId = controlReq.requestId
                                            )
                                        )
                                    }
                                )
                            } else {
                                val controllerName = matchState.playerById(controlReq.currentControllerId)?.name ?: "opponent"
                                Text(
                                    text = "Waiting for $controllerName to approve control of ${controlReq.cardName}...",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ArenaCyan
                                )
                            }
                        }
                    }
                }

                if (showConcedeBanner) {
                    TabletopConcedeBanner(
                        players = matchState.players,
                        concededPlayerIds = matchState.concededPlayerIds,
                        isGuestPeer = isGuestPeer,
                        isMultiplayer = isMultiplayer,
                        onReturnToRoomClick = {
                            pendingConfirm = PendingConfirmation(
                                title = "Return All Players to Room?",
                                message = "Bring everyone back to the Post-Match Game Room to swap decks, sideboard, or adjust rules?",
                                confirmLabel = "Return to Room",
                                confirmColor = ArenaCyan,
                                onConfirm = onReturnToRoom
                            )
                        },
                        onRematchClick = {
                            pendingConfirm = PendingConfirmation(
                                title = "Start New Game / Rematch?",
                                message = "Reset the board, life totals, and shuffle decks for a fresh match?",
                                confirmLabel = "Start Rematch",
                                confirmColor = ArenaGold,
                                onConfirm = onRestartMatch
                            )
                        },
                        onExitClick = { requestExitToHome() },
                        onHideClick = { dismissedConcedeSignature = concedeSignature }
                    )
                }
            }
        }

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
                    pendingTargetSourceCard = card
                },
                onInspectCard = { card ->
                    if (!handleInteractiveSelection(card.instanceId)) {
                        inspectSide = InspectSide.LEFT
                        inspectedCardId = card.instanceId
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
                    inspectedCardId = nextCard.instanceId
                },
                players = matchState.players,
                viewerPlayerId = localPlayer.playerId,
                isMultiplayer = isMultiplayer,
                ownerRevealsTopCard = ownerSeat?.revealTopOfLibrary == true,
                isTopOfLibrary = isTopOfOwnerLib,
                hasAttachedArrows = inspectedCard.instanceId in arrowCardIds,
                attachedHostName = hostName,
                alignment = if (inspectSide == InspectSide.LEFT) Alignment.CenterStart else Alignment.CenterEnd,
                onDismiss = {
                    inspectedCardId = null
                    if (reopenSpreadHandOnInspectorDismiss) {
                        reopenSpreadHandOnInspectorDismiss = false
                        showSpreadHandModal = true
                    }
                },
                onReadCard = { readCardTarget = inspectedCard },
                onToggleTap = {
                    reopenSpreadHandOnInspectorDismiss = false
                    onDispatchAction(GameAction.TapCard(inspectedCard.instanceId))
                },
                onStartTargetingFromCard = {
                    reopenSpreadHandOnInspectorDismiss = false
                    pendingAttachSourceCard = null
                    pendingTargetSourceCard = inspectedCard
                    inspectedCardId = null
                },
                onRemoveArrowsFromCard = {
                    reopenSpreadHandOnInspectorDismiss = false
                    onDispatchAction(GameAction.RemoveArrowsFromCard(inspectedCard.instanceId))
                },
                onStartAttachFromCard = {
                    reopenSpreadHandOnInspectorDismiss = false
                    pendingTargetSourceCard = null
                    pendingAttachSourceCard = inspectedCard
                    inspectedCardId = null
                },
                onDetachCard = {
                    reopenSpreadHandOnInspectorDismiss = false
                    onDispatchAction(GameAction.AttachCard(sourceCardId = inspectedCard.instanceId, targetCardId = null))
                },
                onModifyCounter = { type, delta ->
                    reopenSpreadHandOnInspectorDismiss = false
                    onDispatchAction(GameAction.ModifyCounter(inspectedCard.instanceId, type, delta))
                },
                onAdjustTempPt = { pDelta, tDelta, reset ->
                    reopenSpreadHandOnInspectorDismiss = false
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
                    reopenSpreadHandOnInspectorDismiss = false
                    onDispatchAction(
                        GameAction.UpdateCardMetadata(
                            instanceId = inspectedCard.instanceId,
                            toggleDoesNotUntap = true
                        )
                    )
                },
                onSetAnnotation = { text ->
                    reopenSpreadHandOnInspectorDismiss = false
                    onDispatchAction(
                        GameAction.UpdateCardMetadata(
                            instanceId = inspectedCard.instanceId,
                            setAnnotation = text,
                            updateAnnotation = true
                        )
                    )
                },
                onTransformOrFlip = { toggleFaceDown ->
                    reopenSpreadHandOnInspectorDismiss = false
                    onDispatchAction(
                        GameAction.TransformCard(
                            instanceId = inspectedCard.instanceId,
                            toggleFaceDown = toggleFaceDown
                        )
                    )
                },
                onCloneCard = {
                    reopenSpreadHandOnInspectorDismiss = false
                    onDispatchAction(
                        GameAction.CloneCard(
                            sourceCardId = inspectedCard.instanceId,
                            newInstanceId = UUID.randomUUID().toString(),
                            controllerId = localPlayer.playerId
                        )
                    )
                    inspectedCardId = null
                },
                onSpawnLinkedToken = {
                    reopenSpreadHandOnInspectorDismiss = false
                    onSpawnLinkedToken(inspectedCard)
                },
                onToggleRow = {
                    reopenSpreadHandOnInspectorDismiss = false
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
                    reopenSpreadHandOnInspectorDismiss = false
                    onDispatchAction(
                        GameAction.MoveCard(
                            instanceId = inspectedCard.instanceId,
                            targetZone = GameZone.BATTLEFIELD,
                            newControllerId = newControllerId
                        )
                    )
                    inspectedCardId = null
                },
                onRequestControl = {
                    reopenSpreadHandOnInspectorDismiss = false
                    onDispatchAction(
                        GameAction.RequestCardControl(
                            requesterId = localPlayer.playerId,
                            cardId = inspectedCard.instanceId
                        )
                    )
                    inspectedCardId = null
                },
                onRevealCard = {
                    reopenSpreadHandOnInspectorDismiss = false
                    onDispatchAction(
                        GameAction.RevealCards(
                            playerId = localPlayer.playerId,
                            cardInstanceIds = listOf(inspectedCard.instanceId),
                            title = "Revealed Card (${inspectedCard.zone.displayName})"
                        )
                    )
                    inspectedCardId = null
                },
                onMoveToZone = { targetZone, enterTapped, toBottom, isFaceDown, libraryOffset ->
                    reopenSpreadHandOnInspectorDismiss = false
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
                    inspectedCardId = null
                }
            )
        }

        // Optional non-blocking Player Presence Sheet (opened only when tapping an Away notice/badge)
        if (showPresenceDialog && isMultiplayer) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(500f)
                    .background(Color(0xA6070C16))
                    .clickable(
                        indication = null,
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    ) { showPresenceDialog = false },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ArenaSurfaceDark,
                    border = BorderStroke(1.5.dp, ArenaGold.copy(alpha = 0.7f)),
                    shadowElevation = 20.dp,
                    modifier = Modifier
                        .widthIn(min = 340.dp, max = 500.dp)
                        .heightIn(max = 360.dp)
                        .clickable(
                            indication = null,
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        ) { /* consume clicks inside card */ }
                ) {
                    Column(
                        modifier = Modifier
                            .padding(18.dp)
                            .verticalScrollWithIndicator(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Eye,
                                contentDescription = null,
                                tint = ArenaGold,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Tabletop Presence (⏱ ${formatMatchTimer(matchElapsedSeconds)})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }

                        Text(
                            text = "The match stays live and playable while anyone is away. Returning players automatically re-sync to the current board.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ArenaOnSurfaceVariantDark,
                            textAlign = TextAlign.Center
                        )

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            matchState.players.forEach { seat ->
                                val isConceded = seat.playerId in matchState.concededPlayerIds
                                val isPresent = seat.playerId in presentPlayerIds ||
                                    seat.playerId == localPlayer.playerId
                                val seatAccent = seatAccentColor(seat.seatColorIndex)
                                val borderTint = when {
                                    isConceded -> ArenaOutlineVariantDark
                                    isPresent -> ArenaEmerald.copy(alpha = 0.5f)
                                    else -> ArenaGold.copy(alpha = 0.55f)
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = ArenaSurfaceContainerDark,
                                    border = BorderStroke(1.dp, borderTint),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(seatAccent)
                                            )
                                            Text(
                                                text = buildString {
                                                    append(seat.name)
                                                    if (seat.playerId == localPlayer.playerId) append(" (You)")
                                                    else if (seat.playerId == hostSeatId) append(" (Host)")
                                                },
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isConceded) ArenaOnSurfaceVariantDark else Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        val statusText = when {
                                            isConceded -> "🏳️ Conceded"
                                            isPresent -> "✓ Present"
                                            else -> "⏳ Away"
                                        }
                                        val statusColor = when {
                                            isConceded -> ArenaOnSurfaceVariantDark
                                            isPresent -> ArenaEmerald
                                            else -> ArenaGold
                                        }
                                        ArenaStatusPill(text = statusText, color = statusColor)
                                    }
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isGuestPeer) {
                                Button(
                                    onClick = {
                                        onRequestSync()
                                        showPresenceDialog = false
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ArenaCyan)
                                ) {
                                    Text(
                                        text = "Re-Sync with Host",
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF041E2B)
                                    )
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        showPresenceDialog = false
                                        onOpenMultiplayerLobby()
                                    },
                                    border = BorderStroke(1.dp, ArenaGold.copy(alpha = 0.65f))
                                ) {
                                    Text("Open Lobby", color = ArenaGold)
                                }
                            }

                            Button(
                                onClick = { showPresenceDialog = false },
                                colors = ButtonDefaults.buttonColors(containerColor = ArenaSurfaceContainerDark)
                            ) {
                                Text("Back to Match", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    // --- Modals ---

    zoneBrowserTarget?.let { (zonePlayerId, zone) ->
        val isBlockedHiddenOpponentZone = isMultiplayer &&
            zonePlayerId != localPlayer.playerId &&
            (zone == GameZone.HAND || zone == GameZone.LIBRARY || zone == GameZone.SIDEBOARD)

        if (isBlockedHiddenOpponentZone) {
            zoneBrowserTarget = null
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
                    zoneBrowserTarget = null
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
                    zoneBrowserTarget = null
                    inspectSide = if (zonePlayerId == localPlayer.playerId) InspectSide.LEFT else InspectSide.RIGHT
                    inspectedCardId = card.instanceId
                }
            )
        }
    }

    showTokenCreatorForPlayerId?.let { defaultSeatId ->
        val allowedPlayers = if (isMultiplayer) listOf(localPlayer) else matchState.players
        TokenCreatorModal(
            players = allowedPlayers,
            defaultControllerId = if (isMultiplayer) localPlayer.playerId else defaultSeatId,
            onSearchTokens = onSearchTokens,
            onSpawnOracleToken = onSpawnOracleToken,
            onCreateTokens = onSpawnCustomTokens,
            onDismiss = { showTokenCreatorForPlayerId = null }
        )
    }

    scryPromptPlayerId?.let { targetPlayerId ->
        val libCards = matchState.cardsInZone(targetPlayerId, GameZone.LIBRARY)
        ScryCountPromptDialog(
            librarySize = libCards.size,
            onConfirmCount = { chosenX ->
                scryPromptPlayerId = null
                val actualCards = libCards.take(chosenX)
                if (actualCards.isNotEmpty()) {
                    onDispatchAction(
                        GameAction.LogEffect(
                            playerId = targetPlayerId,
                            effectMessage = "Looking at top ${actualCards.size} card${if (actualCards.size == 1) "" else "s"} of Library"
                        )
                    )
                    activeScrySession = Triple(
                        targetPlayerId,
                        actualCards.size,
                        actualCards.map { it.instanceId }
                    )
                }
            },
            onDismiss = { scryPromptPlayerId = null }
        )
    }

    activeScrySession?.let { (scryPlayerId, initialChosenCount, lockedIds) ->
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
                activeScrySession = if (remaining.isEmpty()) null else Triple(scryPlayerId, initialChosenCount, remaining)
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
                activeScrySession = if (remaining.isEmpty()) null else Triple(scryPlayerId, initialChosenCount, remaining)
            },
            onInspectCard = { card ->
                readCardTarget = card
            },
            onDismiss = { activeScrySession = null }
        )
    }

    showDrawMillModalForPlayerId?.let { targetPlayerId ->
        LibraryBatchActionModal(
            onDrawCount = { count ->
                onDispatchAction(GameAction.DrawCard(targetPlayerId, count))
                showDrawMillModalForPlayerId = null
            },
            onMillCount = { count ->
                onDispatchAction(GameAction.ScryMillTop(targetPlayerId, millCount = count))
                showDrawMillModalForPlayerId = null
            },
            onExileTopCount = { count, isFaceDown ->
                onDispatchAction(GameAction.ExileTopCards(targetPlayerId, count = count, isFaceDown = isFaceDown))
                showDrawMillModalForPlayerId = null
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
                showDrawMillModalForPlayerId = null
            },
            onMulliganTo = { handSize ->
                showDrawMillModalForPlayerId = null
                pendingConfirm = PendingConfirmation(
                    title = "Mulligan to $handSize?",
                    message = "Shuffle your hand back into your Library and draw $handSize new card(s)?",
                    confirmLabel = "Mulligan to $handSize",
                    confirmColor = ArenaGold,
                    onConfirm = {
                        onDispatchAction(GameAction.Mulligan(targetPlayerId, handSize = handSize))
                    }
                )
            },
            onDismiss = { showDrawMillModalForPlayerId = null }
        )
    }

    showCountersModalForPlayerId?.let { pid ->
        TabletopCountersModalHost(
            matchState = matchState,
            targetPlayerId = pid,
            localPlayer = localPlayer,
            isMultiplayer = isMultiplayer,
            onDispatchAction = onDispatchAction,
            onDismiss = { showCountersModalForPlayerId = null }
        )
    }

    activeMatchToolsTab?.let { tab ->
        MatchToolsAndLogModal(
            selectedTab = tab,
            onSelectTab = { activeMatchToolsTab = it },
            localPlayer = localPlayer,
            opponentPlayer = opponentPlayer,
            allPlayers = matchState.players,
            isMultiplayer = isMultiplayer,
            matchElapsedSeconds = matchElapsedSeconds,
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
                inspectedLogCardPreview = live ?: cardRef.toPreviewCardInstance()
            },
            onExitToHome = {
                activeMatchToolsTab = null
                requestExitToHome()
            },
            onDismiss = { activeMatchToolsTab = null }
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

    if (showSpreadHandModal) {
        HandSpreadModal(
            handCards = localHand,
            viewMode = spreadHandViewMode,
            onViewModeChange = { spreadHandViewMode = it },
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
                reopenSpreadHandOnInspectorDismiss = true
                showSpreadHandModal = false
                inspectSide = InspectSide.LEFT
                inspectedCardId = card.instanceId
            },
            onDismiss = {
                reopenSpreadHandOnInspectorDismiss = false
                showSpreadHandModal = false
            }
        )
    }

    if (showThemePickerModal) {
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
            onDismiss = { showThemePickerModal = false }
        )
    }

    TabletopRevealShowcaseHost(
        matchState = matchState,
        localPlayerId = localPlayer.playerId,
        isMultiplayer = isMultiplayer,
        onInspectPreview = { inspectedLogCardPreview = it },
        onDispatchAction = onDispatchAction
    )

    readCardTarget?.let { card ->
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
                readCardTarget = current
                if (inspectedCardId != null) {
                    inspectedCardId = current.instanceId
                }
            },
            onDismiss = { readCardTarget = null }
        )
    }

    inspectedLogCardPreview?.let { previewCard ->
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
                inspectedLogCardPreview = current
            },
            onDismiss = { inspectedLogCardPreview = null }
        )
    }

    if (showHelpModal) {
        HelpAndControlsDialog(
            initialTab = HelpGuideTab.TABLETOP,
            isInMatch = true,
            onDismiss = { showHelpModal = false }
        )
    }

    pendingConfirm?.let { confirm ->
        ArenaConfirmDialog(
            title = confirm.title,
            message = confirm.message,
            confirmLabel = confirm.confirmLabel,
            confirmColor = confirm.confirmColor,
            onConfirm = confirm.onConfirm,
            onDismiss = { pendingConfirm = null }
        )
    }
}

@Composable
private fun TabletopAwayNoticeBanner(
    awayPlayers: List<PlayerState>,
    isHostCurrentlyAway: Boolean,
    isGuestPeer: Boolean,
    onOpenPresence: () -> Unit,
    onRequestSync: () -> Unit,
    onDismiss: () -> Unit
) {
    val awaySummary = when {
        awayPlayers.size == 1 && isHostCurrentlyAway ->
            "⏳ ${awayPlayers.first().name} (Host) is away • Syncs on return"
        awayPlayers.size == 1 ->
            "⏳ ${awayPlayers.first().name} is away from screen"
        else ->
            "⏳ ${awayPlayers.joinToString(", ") { it.name }} are away"
    }
    Surface(
        onClick = onOpenPresence,
        shape = RoundedCornerShape(14.dp),
        color = ArenaSurfaceDark.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, ArenaGold.copy(alpha = 0.65f)),
        shadowElevation = 6.dp,
        modifier = Modifier.widthIn(max = 460.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = awaySummary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = ArenaGold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (isGuestPeer) {
                ArenaStatusPill(
                    text = "Sync",
                    color = ArenaCyan,
                    onClick = onRequestSync
                )
            }
            Icon(
                imageVector = ArenaIcons.Close,
                contentDescription = "Dismiss away notice",
                tint = ArenaOnSurfaceVariantDark,
                modifier = Modifier
                    .size(14.dp)
                    .clickable(onClick = onDismiss)
            )
        }
    }
}

@Composable
private fun TabletopConcedeBanner(
    players: List<PlayerState>,
    concededPlayerIds: Set<String>,
    isGuestPeer: Boolean,
    isMultiplayer: Boolean,
    onReturnToRoomClick: () -> Unit,
    onRematchClick: () -> Unit,
    onExitClick: () -> Unit,
    onHideClick: () -> Unit
) {
    val concededNames = players
        .filter { it.playerId in concededPlayerIds }
        .joinToString(", ") { it.name }
    val remainingWinners = players.filter { it.playerId !in concededPlayerIds }
    val summaryText = if (remainingWinners.size == 1) {
        "🏆 ${remainingWinners.first().name} Wins! ($concededNames conceded)"
    } else {
        "🏳️ $concededNames conceded (${remainingWinners.size} players remaining)"
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ArenaSurfaceDark.copy(alpha = 0.97f),
        border = BorderStroke(1.5.dp, ArenaGold),
        shadowElevation = 12.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = summaryText,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ArenaGold
            )
            if (!isGuestPeer && isMultiplayer) {
                ArenaStatusPill(
                    text = "Return to Room",
                    color = ArenaCyan,
                    onClick = onReturnToRoomClick
                )
            }
            if (!isGuestPeer) {
                ArenaStatusPill(
                    text = "Rematch",
                    color = ArenaEmerald,
                    onClick = onRematchClick
                )
            }
            ArenaStatusPill(
                text = "Exit",
                color = ArenaCrimson,
                onClick = onExitClick
            )
            ArenaStatusPill(
                text = "Hide",
                color = ArenaOnSurfaceVariantDark,
                onClick = onHideClick
            )
        }
    }
}

@Composable
private fun TabletopCountersModalHost(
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
private fun TabletopRevealShowcaseHost(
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

// ============================================================================================
// 1. LEFT COCKATRICE PHASE RAIL
// ============================================================================================

@Composable
private fun CockatricePhaseRail(
    turnNumber: Int,
    matchElapsedSeconds: Long,
    currentPhase: TurnPhase,
    isLocalPlayerTurn: Boolean,
    canControlPhases: Boolean,
    activePlayerShortName: String? = null,
    activePlayerSeatColor: Color? = null,
    onOpenActionLog: () -> Unit,
    onSelectPhase: (TurnPhase) -> Unit,
    onPassTurn: () -> Unit,
    onSendPriorityAlert: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tabletopPalette = LocalTabletopPalette.current
    Surface(
        color = tabletopPalette.hudSurface.copy(alpha = 0.93f),
        border = BorderStroke(1.dp, tabletopPalette.outlineVariant),
        modifier = modifier
            .width(48.dp)
            .fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 3.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Turn Counter + Live Game Timer Badge (Tap to open Action Log)
            val turnBorder = activePlayerSeatColor?.copy(alpha = 0.8f)
                ?: if (isLocalPlayerTurn) tabletopPalette.accentPrimary.copy(alpha = 0.7f) else tabletopPalette.outline
            Surface(
                onClick = onOpenActionLog,
                shape = RoundedCornerShape(7.dp),
                color = if (isLocalPlayerTurn) tabletopPalette.accentPrimaryContainer else tabletopPalette.hudSurfaceContainer,
                border = BorderStroke(1.dp, turnBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(vertical = 2.dp, horizontal = 2.dp)
                ) {
                    Text(
                        text = "T$turnNumber",
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isLocalPlayerTurn) ArenaGold else Color.White,
                        maxLines = 1
                    )
                    if (!activePlayerShortName.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (activePlayerSeatColor != null) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(activePlayerSeatColor)
                                )
                            }
                            Text(
                                text = activePlayerShortName.take(5),
                                fontSize = 7.sp,
                                fontWeight = FontWeight.Bold,
                                color = activePlayerSeatColor ?: Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }
                    Text(
                        text = formatMatchTimer(matchElapsedSeconds),
                        fontSize = 7.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = ArenaCyan,
                        maxLines = 1
                    )
                }
            }

            // Direct-Click Phase Steps (Locked on Opponent's Turn in P2P)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScrollWithIndicator(rememberScrollState(), thickness = 2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
            ) {
                TurnPhase.entries.forEach { phase ->
                    val isActive = phase == currentPhase
                    val activeAccent = if (phase.isCombatStep) ArenaCrimson else ArenaGold
                    val activeBg = if (phase.isCombatStep) ArenaCrimsonContainer else ArenaGoldContainer
                    Surface(
                        onClick = { if (canControlPhases) onSelectPhase(phase) },
                        enabled = canControlPhases,
                        shape = RoundedCornerShape(6.dp),
                        color = when {
                            isActive -> activeBg
                            phase.isCombatStep -> ArenaSurfaceContainerDark.copy(alpha = 0.7f)
                            else -> Color.Transparent
                        },
                        border = if (isActive) {
                            BorderStroke(1.dp, activeAccent)
                        } else {
                            BorderStroke(0.5.dp, ArenaOutlineVariantDark)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(23.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = phase.railLabel,
                                fontSize = 8.5.sp,
                                fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = when {
                                    isActive -> activeAccent
                                    !canControlPhases -> ArenaOutlineDark
                                    phase.isCombatStep -> Color(0xFFFCA5A5)
                                    else -> ArenaOnSurfaceVariantDark
                                },
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // 1-Tap Pass Turn (on your turn) OR Priority Response Ping (on opponent's turn in P2P)
            Surface(
                onClick = {
                    if (canControlPhases) onPassTurn() else onSendPriorityAlert()
                },
                shape = RoundedCornerShape(7.dp),
                color = if (canControlPhases) ArenaCyanContainer else ArenaGoldContainer,
                border = BorderStroke(
                    1.dp,
                    if (canControlPhases) ArenaCyan.copy(alpha = 0.65f) else ArenaGold.copy(alpha = 0.8f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (canControlPhases) "PASS" else "⚡RESP",
                        fontSize = 7.8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (canControlPhases) ArenaCyan else ArenaGold
                    )
                }
            }
        }
    }
}

// ============================================================================================
// 2. OPPONENT HUD STRIP & CENTER BATTLE DIVIDER
// ============================================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OpponentHudStrip(
    opponent: PlayerState,
    allOpponents: List<PlayerState>,
    isMultiplayer: Boolean,
    isOpponentActiveTurn: Boolean,
    isOpponentAway: Boolean = false,
    onAwayBadgeTapped: () -> Unit = {},
    topLibraryCard: CardInstance?,
    commandCount: Int,
    libraryCount: Int,
    handCount: Int,
    graveyardCount: Int,
    exileCount: Int,
    isTargetSelectionActive: Boolean,
    onSelectOpponent: (PlayerState) -> Unit,
    onLifeBadgePositioned: (LayoutCoordinates) -> Unit,
    onLifeBadgeTapped: () -> Unit,
    onLifeDelta: (Int) -> Unit,
    onOpenCountersModal: () -> Unit,
    onOpponentDraw: () -> Unit,
    onOpponentUntapAll: () -> Unit,
    onOpponentTokenModal: () -> Unit,
    onInspectRevealedTopCard: (CardInstance) -> Unit,
    onOpenZone: (GameZone) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScrollWithIndicator(rememberScrollState(), thickness = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: Opponent Seat Switcher + Targetable Life Control + Counters
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (allOpponents.size > 1) {
                allOpponents.forEach { seat ->
                    val isSelected = seat.playerId == opponent.playerId
                    HudCompactChip(
                        label = "${seat.name} (${seat.life})",
                        accent = if (isSelected) ArenaCrimson else ArenaOnSurfaceVariantDark,
                        filled = isSelected,
                        onClick = { onSelectOpponent(seat) }
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isOpponentActiveTurn) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(ArenaCrimson)
                        )
                    }
                    Text(
                        text = opponent.name,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1
                    )
                    if (isOpponentAway) {
                        Surface(
                            onClick = onAwayBadgeTapped,
                            shape = RoundedCornerShape(6.dp),
                            color = ArenaGoldContainer.copy(alpha = 0.9f),
                            border = BorderStroke(0.8.dp, ArenaGold.copy(alpha = 0.7f))
                        ) {
                            Text(
                                text = "⏳ Away",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = ArenaGold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            // Opponent Life Pill (Read-Only Targetable Badge in P2P; Editable in Solo Goldfish)
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = if (isTargetSelectionActive) ArenaCrimsonContainer else ArenaSurfaceContainerDark,
                border = BorderStroke(
                    width = if (isTargetSelectionActive) 1.5.dp else 1.dp,
                    color = if (isTargetSelectionActive) ArenaGold else ArenaCrimson.copy(alpha = 0.6f)
                ),
                modifier = Modifier
                    .onGloballyPositioned(onLifeBadgePositioned)
                    .combinedClickable(
                        onClick = onLifeBadgeTapped,
                        onLongClick = onOpenCountersModal
                    )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    if (!isMultiplayer) {
                        Text(
                            text = "−5",
                            fontSize = 9.sp,
                            color = ArenaCrimson,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { onLifeDelta(-5) }
                        )
                        Text(
                            text = "−",
                            fontSize = 11.sp,
                            color = Color(0xFFFCA5A5),
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .padding(horizontal = 2.dp)
                                .clickable { onLifeDelta(-1) }
                        )
                    }
                    Icon(
                        imageVector = ArenaIcons.Heart,
                        contentDescription = null,
                        tint = ArenaCrimson,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = opponent.life.toString(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    if (!isMultiplayer) {
                        Text(
                            text = "+",
                            fontSize = 11.sp,
                            color = ArenaEmerald,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .padding(horizontal = 2.dp)
                                .clickable { onLifeDelta(1) }
                        )
                        Text(
                            text = "+5",
                            fontSize = 9.sp,
                            color = ArenaEmerald,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { onLifeDelta(5) }
                        )
                    }
                }
            }

            val cmdTotal = opponent.commanderDamageReceived.values.sum()
            if (opponent.poisonCounters > 0 || cmdTotal > 0 || opponent.energyCounters > 0) {
                HudCompactChip(
                    label = buildString {
                        if (opponent.poisonCounters > 0) append("Psn:${opponent.poisonCounters} ")
                        if (cmdTotal > 0) append("Cmd:$cmdTotal ")
                        if (opponent.energyCounters > 0) append("E:${opponent.energyCounters}")
                    }.trim(),
                    accent = ArenaGold,
                    onClick = onOpenCountersModal
                )
            }

            if (opponent.totalFloatingMana > 0 || opponent.manaPoolLocked) {
                val manaSummary = if (opponent.totalFloatingMana > 0) {
                    opponent.manaPool.entries.joinToString(" ") { "${it.value}${it.key}" }
                } else {
                    "Locked"
                }
                HudCompactChip(
                    label = "Pool: $manaSummary",
                    accent = if (opponent.manaPoolLocked) ArenaGold else ArenaCyan,
                    icon = if (opponent.manaPoolLocked) ArenaIcons.Lock else null,
                    onClick = onOpenCountersModal
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        // Right: Opponent Zone Chips (Hidden Zones & Goldfish Helpers Locked in P2P)
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (topLibraryCard != null) {
                HudCompactChip(
                    label = "Top: ${topLibraryCard.name}",
                    accent = ArenaGold,
                    icon = ArenaIcons.Eye,
                    onClick = { onInspectRevealedTopCard(topLibraryCard) }
                )
            }
            HudCompactChip(
                label = if (opponent.commanderTax > 0) "CMD $commandCount (+${opponent.commanderTax})" else "CMD $commandCount",
                accent = ArenaGold,
                onClick = { onOpenZone(GameZone.COMMAND) }
            )
            if (isMultiplayer) {
                ArenaStatusPill(text = "Lib $libraryCount", color = ArenaOutlineDark, icon = ArenaIcons.Lock)
                ArenaStatusPill(text = "Hand $handCount", color = ArenaOutlineDark, icon = ArenaIcons.Lock)
            } else {
                HudCompactChip(
                    label = "Lib $libraryCount",
                    accent = ArenaCyan,
                    onClick = onOpponentDraw,
                    onLongClick = { onOpenZone(GameZone.LIBRARY) }
                )
                HudCompactChip("Hand $handCount", ArenaOnSurfaceVariantDark, onClick = { onOpenZone(GameZone.HAND) })
            }
            HudCompactChip("GY $graveyardCount", ArenaOnSurfaceVariantDark, onClick = { onOpenZone(GameZone.GRAVEYARD) })
            HudCompactChip("Ex $exileCount", Color(0xFFC084FC), onClick = { onOpenZone(GameZone.EXILE) })
            if (!isMultiplayer) {
                HudCompactChip("Untap", ArenaOnSurfaceVariantDark, onClick = onOpponentUntapAll)
                HudCompactChip("+Token", ArenaEmerald, onClick = onOpponentTokenModal)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HudCompactChip(
    label: String,
    accent: Color,
    filled: Boolean = false,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = if (filled) accent.copy(alpha = 0.22f) else ArenaSurfaceContainerDark,
        border = BorderStroke(1.dp, accent.copy(alpha = if (filled) 0.75f else 0.35f)),
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(10.dp))
            }
            Text(
                text = label,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (filled) Color.White else accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CenterBattleDividerStrip(
    activePlayerName: String,
    currentPhase: TurnPhase,
    latestLogMessage: String?,
    arrowCount: Int,
    selectedArrowColorHex: Long,
    onSelectArrowColor: (Long) -> Unit,
    onClearArrows: () -> Unit,
    onOpenLog: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(20.dp),
        contentAlignment = Alignment.Center
    ) {
        HorizontalDivider(
            color = if (currentPhase.isCombatStep) {
                ArenaCrimson.copy(alpha = 0.45f)
            } else {
                ArenaOutlineDark.copy(alpha = 0.65f)
            },
            thickness = 1.dp,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Active Turn & Phase Pill
            Surface(
                shape = RoundedCornerShape(50),
                color = ArenaSurfaceHighDark,
                border = BorderStroke(
                    1.dp,
                    if (currentPhase.isCombatStep) ArenaCrimson.copy(alpha = 0.7f) else ArenaGold.copy(alpha = 0.55f)
                )
            ) {
                Text(
                    text = "$activePlayerName • ${currentPhase.label}",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (currentPhase.isCombatStep) Color(0xFFFECACA) else ArenaGold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp)
                )
            }

            // Live Cockatrice Action Ticker (taps to open full Action Log)
            if (!latestLogMessage.isNullOrBlank()) {
                Surface(
                    onClick = onOpenLog,
                    shape = RoundedCornerShape(50),
                    color = ArenaSurfaceDark.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, ArenaOutlineVariantDark),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(horizontal = 6.dp)
                ) {
                    Text(
                        text = latestLogMessage,
                        fontSize = 9.sp,
                        color = ArenaOnSurfaceVariantDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp)
                    )
                }
            }

            // Always-visible Targeting Arrow Color Selector (+ Clear pill when arrows exist)
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ArenaSurfaceDark.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, ArenaOutlineVariantDark)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Target,
                            contentDescription = "Arrow color",
                            tint = Color(selectedArrowColorHex),
                            modifier = Modifier.size(10.dp)
                        )
                        ARROW_COLOR_PRESETS.forEach { (hex, _) ->
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        width = if (selectedArrowColorHex == hex) 1.5.dp else 0.dp,
                                        color = Color.White,
                                        shape = CircleShape
                                    )
                                    .clickable { onSelectArrowColor(hex) }
                            )
                        }
                    }
                }
                if (arrowCount > 0) {
                    Surface(
                        onClick = onClearArrows,
                        shape = RoundedCornerShape(50),
                        color = ArenaCrimsonContainer,
                        border = BorderStroke(1.dp, ArenaCrimson)
                    ) {
                        Text(
                            text = "Clear ($arrowCount)",
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFECACA),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================================
// 3. PLAYMAT LANES, SMART STACKING & ATTACHMENT RENDERING
// ============================================================================================

@Composable
private fun PlaymatBattlefieldLane(
    laneTitle: String,
    cards: List<CardInstance>,
    allControllerBattlefield: List<CardInstance>,
    arrowCardIds: Set<String>,
    splitLandsAndOthers: Boolean,
    isSelectionHighlight: Boolean,
    cardHeight: Dp,
    onTapCard: (CardInstance) -> Unit,
    onLongPressCard: (CardInstance) -> Unit,
    onCardPositioned: (String, LayoutCoordinates) -> Unit,
    rootCoordinatesProvider: () -> LayoutCoordinates?,
    onStartArrowDrag: (String, Offset) -> Unit,
    onUpdateArrowDrag: (Offset) -> Unit,
    onEndArrowDrag: (String, Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabletopPalette = LocalTabletopPalette.current
    val laneAlpha = if (tabletopPalette.themeId.usesImageBackdrop) 0.22f else 0.34f
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(tabletopPalette.hudSurfaceLow.copy(alpha = laneAlpha))
            .border(
                width = 0.8.dp,
                color = if (isSelectionHighlight) tabletopPalette.accentSecondary.copy(alpha = 0.45f) else tabletopPalette.outlineVariant.copy(alpha = 0.7f),
                shape = RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        // Subtle watermarked micro-label
        Text(
            text = laneTitle,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = ArenaOnSurfaceVariantDark.copy(alpha = 0.32f),
            modifier = Modifier.align(Alignment.TopStart)
        )

        if (splitLandsAndOthers) {
            Text(
                text = "ARTIFACTS & ENCHANTMENTS",
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = ArenaOnSurfaceVariantDark.copy(alpha = 0.32f),
                modifier = Modifier.align(Alignment.TopEnd)
            )
        }

        if (cards.isEmpty()) return@Box

        if (splitLandsAndOthers) {
            val (lands, others) = remember(cards) { partitionBacklineCards(cards) }
            val landGroups = remember(lands, allControllerBattlefield, arrowCardIds) {
                groupBattlefieldCards(lands, allControllerBattlefield, arrowCardIds)
            }
            val otherGroups = remember(others, allControllerBattlefield, arrowCardIds) {
                groupBattlefieldCards(others, allControllerBattlefield, arrowCardIds)
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (landGroups.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(if (otherGroups.isEmpty()) 1f else landGroups.size.coerceAtLeast(1).toFloat())
                            .fillMaxHeight(),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(
                            modifier = Modifier.horizontalScrollWithIndicator(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.Start),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            landGroups.forEach { group ->
                                BattlefieldGroupCluster(
                                    group = group,
                                    cardHeight = cardHeight,
                                    onTapCard = onTapCard,
                                    onLongPressCard = onLongPressCard,
                                    onCardPositioned = onCardPositioned,
                                    rootCoordinatesProvider = rootCoordinatesProvider,
                                    onStartArrowDrag = onStartArrowDrag,
                                    onUpdateArrowDrag = onUpdateArrowDrag,
                                    onEndArrowDrag = onEndArrowDrag
                                )
                            }
                        }
                    }
                }

                if (landGroups.isNotEmpty() && otherGroups.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 8.dp)
                            .width(1.dp)
                            .fillMaxHeight(0.65f)
                            .background(ArenaOutlineDark.copy(alpha = 0.55f))
                    )
                }

                if (otherGroups.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(if (landGroups.isEmpty()) 1f else otherGroups.size.coerceAtLeast(1).toFloat())
                            .fillMaxHeight(),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Row(
                            modifier = Modifier.horizontalScrollWithIndicator(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            otherGroups.forEach { group ->
                                BattlefieldGroupCluster(
                                    group = group,
                                    cardHeight = cardHeight,
                                    onTapCard = onTapCard,
                                    onLongPressCard = onLongPressCard,
                                    onCardPositioned = onCardPositioned,
                                    rootCoordinatesProvider = rootCoordinatesProvider,
                                    onStartArrowDrag = onStartArrowDrag,
                                    onUpdateArrowDrag = onUpdateArrowDrag,
                                    onEndArrowDrag = onEndArrowDrag
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val groups = remember(cards, allControllerBattlefield, arrowCardIds) {
                groupBattlefieldCards(cards, allControllerBattlefield, arrowCardIds)
            }
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScrollWithIndicator(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                groups.forEach { group ->
                    BattlefieldGroupCluster(
                        group = group,
                        cardHeight = cardHeight,
                        onTapCard = onTapCard,
                        onLongPressCard = onLongPressCard,
                        onCardPositioned = onCardPositioned,
                        rootCoordinatesProvider = rootCoordinatesProvider,
                        onStartArrowDrag = onStartArrowDrag,
                        onUpdateArrowDrag = onUpdateArrowDrag,
                        onEndArrowDrag = onEndArrowDrag
                    )
                }
            }
        }
    }
}

@Composable
private fun BattlefieldGroupCluster(
    group: BattlefieldVisualGroup,
    cardHeight: Dp,
    onTapCard: (CardInstance) -> Unit,
    onLongPressCard: (CardInstance) -> Unit,
    onCardPositioned: (String, LayoutCoordinates) -> Unit,
    rootCoordinatesProvider: () -> LayoutCoordinates?,
    onStartArrowDrag: (String, Offset) -> Unit,
    onUpdateArrowDrag: (Offset) -> Unit,
    onEndArrowDrag: (String, Offset) -> Unit
) {
    val attachOffsetStep = 14.dp
    val totalLeftPadding = attachOffsetStep * group.attachedCards.size

    Box(contentAlignment = Alignment.CenterStart) {
        // Render attached Auras / Equipment tucked neatly to the left/behind the host permanent
        group.attachedCards.forEachIndexed { index, attached ->
            Box(
                modifier = Modifier.padding(start = attachOffsetStep * index)
            ) {
                BattlefieldCardTile(
                    card = attached,
                    stackCount = 1,
                    isAttachedSubCard = true,
                    cardHeight = cardHeight * 0.90f,
                    onTap = { onTapCard(attached) },
                    onLongPress = { onLongPressCard(attached) },
                    onPositioned = { coords -> onCardPositioned(attached.instanceId, coords) },
                    rootCoordinatesProvider = rootCoordinatesProvider,
                    onStartArrowDrag = { start -> onStartArrowDrag(attached.instanceId, start) },
                    onUpdateArrowDrag = onUpdateArrowDrag,
                    onEndArrowDrag = { end -> onEndArrowDrag(attached.instanceId, end) }
                )
            }
        }

        // Render stack backing shadow if stacked x2+
        val primary = group.primaryCard
        Box(modifier = Modifier.padding(start = totalLeftPadding)) {
            if (group.stackCount > 1) {
                Box(
                    modifier = Modifier
                        .offset(x = 4.dp, y = (-3).dp)
                        .padding(horizontal = if (primary.isTapped) 10.dp else 2.dp)
                        .height(cardHeight)
                        .aspectRatio(0.714f)
                        .graphicsLayer { rotationZ = if (primary.isTapped) 90f else 0f }
                        .clip(RoundedCornerShape(6.dp))
                        .background(ArenaSurfaceHighDark)
                        .border(1.dp, ArenaGold.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                )
            }

            BattlefieldCardTile(
                card = primary,
                stackCount = group.stackCount,
                isAttachedSubCard = false,
                cardHeight = cardHeight,
                onTap = { onTapCard(primary) },
                onLongPress = { onLongPressCard(primary) },
                onPositioned = { coords ->
                    group.stackedCards.forEach { stacked ->
                        onCardPositioned(stacked.instanceId, coords)
                    }
                },
                rootCoordinatesProvider = rootCoordinatesProvider,
                onStartArrowDrag = { start -> onStartArrowDrag(primary.instanceId, start) },
                onUpdateArrowDrag = onUpdateArrowDrag,
                onEndArrowDrag = { end -> onEndArrowDrag(primary.instanceId, end) }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BattlefieldCardTile(
    card: CardInstance,
    stackCount: Int,
    isAttachedSubCard: Boolean,
    cardHeight: Dp,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onPositioned: (LayoutCoordinates) -> Unit,
    rootCoordinatesProvider: () -> LayoutCoordinates?,
    onStartArrowDrag: (Offset) -> Unit,
    onUpdateArrowDrag: (Offset) -> Unit,
    onEndArrowDrag: (Offset) -> Unit
) {
    val rotation by animateFloatAsState(
        targetValue = if (card.isTapped) 90f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "tapRotation"
    )

    var cardCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var currentDragPosInRoot by remember { mutableStateOf(Offset.Zero) }

    fun localPointToRoot(localPoint: Offset): Offset {
        val coords = cardCoordinates
        val rootCoords = rootCoordinatesProvider()
        if (coords != null && coords.isAttached) {
            if (rootCoords != null && rootCoords.isAttached) {
                return rootCoords.localPositionOf(coords, localPoint)
            }
            return coords.localToRoot(localPoint)
        }
        return localPoint
    }

    fun cardCenterInRoot(): Offset {
        val coords = cardCoordinates
        val size = coords?.size
        val localCenter = if (size != null) {
            Offset(size.width / 2f, size.height / 2f)
        } else {
            Offset.Zero
        }
        return localPointToRoot(localCenter)
    }

    val frameColor = when {
        card.doesNotUntap -> ArenaCrimson
        isAttachedSubCard -> ArenaCyan
        card.isToken -> ArenaGold
        else -> ArenaOutlineDark
    }

    Box(
        modifier = Modifier
            .padding(horizontal = if (card.isTapped) 10.dp else 2.dp)
            .height(cardHeight)
            .aspectRatio(0.714f)
            .onGloballyPositioned { coords ->
                cardCoordinates = coords
                onPositioned(coords)
            }
            .pointerInput(card.instanceId) {
                detectDragGestures(
                    onDragStart = { startOffset ->
                        currentDragPosInRoot = localPointToRoot(startOffset)
                        onStartArrowDrag(currentDragPosInRoot)
                    },
                    onDrag = { change, _ ->
                        val posInRoot = localPointToRoot(change.position)
                        change.consume()
                        currentDragPosInRoot = posInRoot
                        onUpdateArrowDrag(currentDragPosInRoot)
                    },
                    onDragEnd = { onEndArrowDrag(currentDragPosInRoot) },
                    onDragCancel = { onEndArrowDrag(cardCenterInRoot()) }
                )
            }
            .graphicsLayer {
                rotationZ = rotation
            }
            .clip(RoundedCornerShape(6.dp))
            .background(ArenaSurfaceContainerDark)
            .border(
                width = if (card.isToken || card.doesNotUntap || isAttachedSubCard) 1.5.dp else 1.dp,
                color = frameColor,
                shape = RoundedCornerShape(6.dp)
            )
            .combinedClickable(
                onClick = onTap,
                onLongClick = onLongPress
            )
    ) {
        val activeUri = card.activeImageUri
        if (card.isFaceDown) {
            ArenaCardBackView(
                sleeveId = LocalCardSleeveId.current,
                label = "MORPH",
                subLabel = "Face-Down",
                cornerRadius = 5.dp,
                modifier = Modifier.fillMaxSize()
            )
        } else if (activeUri != null) {
            AsyncImage(
                model = activeUri,
                contentDescription = card.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(ArenaSurfaceHighDark, ArenaSurfaceDark)
                        )
                    )
                    .padding(3.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = card.name,
                    fontSize = 7.5.sp,
                    lineHeight = 8.5.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = card.typeLine,
                    fontSize = 6.5.sp,
                    color = ArenaOnSurfaceVariantDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Top-Start Badges: Stack Count (`x3`) or "Does Not Untap" Lock
        if (stackCount > 1) {
            Surface(
                color = ArenaGold,
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(2.dp)
            ) {
                Text(
                    text = "×$stackCount",
                    fontSize = 8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF1E1300),
                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 0.5.dp)
                )
            }
        } else if (card.doesNotUntap) {
            Surface(
                color = ArenaCrimsonContainer.copy(alpha = 0.92f),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(2.dp)
            ) {
                Icon(
                    imageVector = ArenaIcons.Lock,
                    contentDescription = "Does Not Untap",
                    tint = ArenaCrimson,
                    modifier = Modifier
                        .padding(2.dp)
                        .size(9.dp)
                )
            }
        }

        // Top-End Counter & Modifier Summary Badge
        val ptCounterKeys = setOf("+1/+1", "-1/-1", "+1/+0", "-1/+0", "+0/+1", "+0/-1")
        val hasPtCounters = card.counters.keys.any { it in ptCounterKeys }
        val pDelta = card.totalPowerDelta
        val tDelta = card.totalToughnessDelta
        val nonPtCounterParts = card.counters.entries
            .filter { it.key !in ptCounterKeys && it.value != 0 }
            .map { (k, v) ->
                when (k) {
                    "Loyalty" -> "L:$v"
                    else -> "${k.take(3)}:$v"
                }
            }
        val summaryParts = buildList {
            if (pDelta != 0 || tDelta != 0 || hasPtCounters) {
                val pStr = if (pDelta >= 0) "+$pDelta" else "$pDelta"
                val tStr = if (tDelta >= 0) "+$tDelta" else "$tDelta"
                add("$pStr/$tStr")
            }
            addAll(nonPtCounterParts)
        }
        if (summaryParts.isNotEmpty()) {
            val summary = summaryParts.joinToString(" ")
            Surface(
                color = ArenaCyanContainer.copy(alpha = 0.92f),
                border = BorderStroke(0.5.dp, ArenaCyan),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp)
            ) {
                Text(
                    text = summary,
                    fontSize = 7.sp,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 0.5.dp)
                )
            }
        }

        // Cockatrice Annotation Ribbon (Bottom-Start or Center)
        if (!card.annotation.isNullOrBlank()) {
            Surface(
                color = ArenaGoldContainer.copy(alpha = 0.92f),
                shape = RoundedCornerShape(3.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(2.dp)
            ) {
                Text(
                    text = card.annotation,
                    fontSize = 6.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = ArenaGold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 0.5.dp)
                )
            }
        }

        // Dynamic P/T Pill (totals only)
        val ptText = card.formattedPowerToughness()
        if (ptText != null) {
            val ptTextColor = when {
                pDelta > 0 || tDelta > 0 -> ArenaEmerald
                pDelta < 0 || tDelta < 0 -> ArenaCrimson
                else -> Color.White
            }
            Surface(
                color = ArenaBgDark.copy(alpha = 0.90f),
                border = BorderStroke(0.5.dp, ArenaOutlineDark),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(2.dp)
            ) {
                Text(
                    text = ptText,
                    fontSize = 7.5.sp,
                    color = ptTextColor,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 0.5.dp)
                )
            }
        }
    }
}

// ============================================================================================
// 4. INTERACTIVE ZERO-MODAL HAND DOCK
// ============================================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun InteractiveHandDock(
    handCards: List<CardInstance>,
    selectedCardId: String?,
    isCollapsed: Boolean,
    sortMode: HandSortMode,
    onToggleCollapsed: () -> Unit,
    onOpenSpreadHand: () -> Unit = {},
    onSelectCard: (CardInstance) -> Unit,
    onLongPressCard: (CardInstance) -> Unit,
    onPlayCard: (
        card: CardInstance,
        targetZone: GameZone,
        enterTapped: Boolean,
        isFaceDown: Boolean,
        toBottom: Boolean
    ) -> Unit,
    onDragStateChanged: (Boolean) -> Unit,
    onChangeSortMode: (HandSortMode) -> Unit,
    onMulliganSeven: () -> Unit,
    onDiscardRandom: () -> Unit,
    onRevealSingleCard: (CardInstance) -> Unit = {},
    onRevealHandToLog: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showHandToolsMenu by remember { mutableStateOf(false) }
    val handScrollState = rememberScrollState()
    val quickCastScrollState = rememberScrollState()
    val selectedCard = remember(handCards, selectedCardId) {
        handCards.firstOrNull { it.instanceId == selectedCardId }
    }

    Box(
        modifier = modifier.padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        // Center Hand Area (Scrollable when > 8 cards; leaves room on right so controls stay pinned)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(end = 96.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Floating Quick-Cast Action Bar right above the selected hand card
            if (selectedCard != null && !isCollapsed) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ArenaSurfaceDark.copy(alpha = 0.97f),
                    border = BorderStroke(1.2.dp, ArenaGold.copy(alpha = 0.75f)),
                    shadowElevation = 12.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .horizontalScrollWithIndicator(quickCastScrollState, thickness = 2.dp)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = selectedCard.name,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1
                        )
                        ManaCostPipsRow(manaCost = selectedCard.manaCost, pipSize = 13.dp)

                        Spacer(Modifier.width(4.dp))

                        if (selectedCard.isPermanentCard()) {
                            HudCompactChip(
                                label = "Play",
                                accent = ArenaEmerald,
                                filled = true,
                                onClick = { onPlayCard(selectedCard, GameZone.BATTLEFIELD, false, false, false) }
                            )
                            HudCompactChip(
                                label = "Tapped",
                                accent = ArenaGold,
                                onClick = { onPlayCard(selectedCard, GameZone.BATTLEFIELD, true, false, false) }
                            )
                        }
                        HudCompactChip(
                            label = if (selectedCard.isPermanentCard()) "To Stack" else "Cast Spell",
                            accent = ArenaCyan,
                            filled = !selectedCard.isPermanentCard(),
                            onClick = { onPlayCard(selectedCard, GameZone.STACK, false, false, false) }
                        )
                        HudCompactChip(
                            label = "Face-Down",
                            accent = ArenaOnSurfaceVariantDark,
                            onClick = { onPlayCard(selectedCard, GameZone.BATTLEFIELD, false, true, false) }
                        )
                        HudCompactChip(
                            label = "Reveal",
                            accent = ArenaGold,
                            icon = ArenaIcons.Eye,
                            onClick = { onRevealSingleCard(selectedCard) }
                        )
                        HudCompactChip(
                            label = "Inspect",
                            accent = ArenaCyan,
                            icon = ArenaIcons.Eye,
                            onClick = { onLongPressCard(selectedCard) }
                        )
                        HudCompactChip(
                            label = "Discard",
                            accent = ArenaCrimson,
                            onClick = { onPlayCard(selectedCard, GameZone.GRAVEYARD, false, false, false) }
                        )
                        HudCompactChip(
                            label = "Bottom Lib",
                            accent = ArenaGold,
                            onClick = { onPlayCard(selectedCard, GameZone.LIBRARY, false, false, true) }
                        )
                        HudCompactChip(
                            label = "Exile FD",
                            accent = Color(0xFFC084FC),
                            onClick = { onPlayCard(selectedCard, GameZone.EXILE, false, true, false) }
                        )
                    }
                }
            }

            if (handCards.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ArenaSurfaceDark.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, ArenaOutlineDark)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Cards,
                            contentDescription = null,
                            tint = ArenaGold,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Hand Empty — 2×Tap Library to Draw",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            } else if (!isCollapsed) {
                val centerIndex = ((handCards.size.coerceAtMost(8)) - 1) / 2f
                Row(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .horizontalScrollWithIndicator(handScrollState)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy((-14).dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    handCards.forEachIndexed { index, card ->
                        val isSelected = card.instanceId == selectedCardId
                        val fanAngle = if (isSelected || handCards.size > 8) {
                            0f
                        } else {
                            ((index - centerIndex) * 1.6f).coerceIn(-8f, 8f)
                        }
                        var dragOffsetY by remember(card.instanceId) { mutableFloatStateOf(0f) }
                        val liftDp by animateDpAsState(
                            targetValue = if (isSelected) (-14).dp else 0.dp,
                            animationSpec = tween(150),
                            label = "handCardLift"
                        )

                        Box(
                            modifier = Modifier
                                .zIndex(if (isSelected) 100f else index.toFloat())
                                .offset(y = liftDp)
                                .offset {
                                    IntOffset(
                                        x = 0,
                                        y = dragOffsetY.roundToInt().coerceAtMost(0)
                                    )
                                }
                                .height(114.dp)
                                .aspectRatio(0.714f)
                                .graphicsLayer { rotationZ = fanAngle }
                                .clip(RoundedCornerShape(8.dp))
                                .background(ArenaSurfaceContainerDark)
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) ArenaGold else ArenaOutlineDark,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .pointerInput(card.instanceId) {
                                    detectVerticalDragGestures(
                                        onDragStart = {
                                            dragOffsetY = 0f
                                            onDragStateChanged(true)
                                        },
                                        onVerticalDrag = { change, dragAmount ->
                                            change.consume()
                                            dragOffsetY += dragAmount
                                        },
                                        onDragEnd = {
                                            onDragStateChanged(false)
                                            if (dragOffsetY < -44f) {
                                                val defaultZone = if (card.isPermanentCard()) {
                                                    GameZone.BATTLEFIELD
                                                } else {
                                                    GameZone.STACK
                                                }
                                                onPlayCard(card, defaultZone, false, false, false)
                                            }
                                            dragOffsetY = 0f
                                        },
                                        onDragCancel = {
                                            onDragStateChanged(false)
                                            dragOffsetY = 0f
                                        }
                                    )
                                }
                                .combinedClickable(
                                    onClick = { onSelectCard(card) },
                                    onLongClick = { onLongPressCard(card) }
                                )
                        ) {
                            val activeUri = card.activeImageUri
                            if (activeUri != null) {
                                AsyncImage(
                                    model = activeUri,
                                    contentDescription = card.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(ArenaSurfaceHighDark, ArenaSurfaceDark)
                                            )
                                        )
                                        .padding(4.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = card.name,
                                        fontSize = 8.sp,
                                        lineHeight = 9.sp,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    ManaCostPipsRow(manaCost = card.manaCost, pipSize = 9.dp)
                                    Text(
                                        text = card.typeLine,
                                        fontSize = 6.5.sp,
                                        color = ArenaOnSurfaceVariantDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Right-Pinned Hand Controls (Stays anchored on the right even when Hand is collapsed!)
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (handCards.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ArenaSurfaceDark.copy(alpha = 0.94f),
                    border = BorderStroke(
                        1.dp,
                        if (isCollapsed) ArenaCyan.copy(alpha = 0.65f) else ArenaOutlineVariantDark
                    ),
                    modifier = Modifier
                        .height(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onToggleCollapsed)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = if (isCollapsed) 8.dp else 6.dp)
                    ) {
                        if (isCollapsed) {
                            Text(
                                text = "Hand (${handCards.size})",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Icon(
                            imageVector = if (isCollapsed) ArenaIcons.ChevronUp else ArenaIcons.ChevronDown,
                            contentDescription = if (isCollapsed) "Expand Hand" else "Minimize Hand",
                            tint = if (isCollapsed) ArenaCyan else ArenaOnSurfaceVariantDark,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                // Spread-Out Hand Popup Button
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ArenaSurfaceDark.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, ArenaGold.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenSpreadHand)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = ArenaIcons.SpreadGrid,
                            contentDescription = "Spread Hand View",
                            tint = ArenaGold,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }

            Box {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ArenaSurfaceDark.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, ArenaOutlineVariantDark),
                    modifier = Modifier
                        .height(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showHandToolsMenu = true }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(horizontal = 7.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Cards,
                            contentDescription = "Hand Tools",
                            tint = ArenaCyan,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "${handCards.size}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                DropdownMenu(
                    expanded = showHandToolsMenu,
                    onDismissRequest = { showHandToolsMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("View Spread Hand (${handCards.size})...") },
                        onClick = {
                            showHandToolsMenu = false
                            onOpenSpreadHand()
                        }
                    )
                    HorizontalDivider(color = ArenaOutlineVariantDark)
                    HandSortMode.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (sortMode == mode) "✓ Sort: ${mode.label}" else "Sort: ${mode.label}"
                                )
                            },
                            onClick = {
                                showHandToolsMenu = false
                                onChangeSortMode(mode)
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Discard Random Card") },
                        onClick = {
                            showHandToolsMenu = false
                            onDiscardRandom()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Reveal Hand...") },
                        onClick = {
                            showHandToolsMenu = false
                            onRevealHandToLog()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Mulligan (New 7)...") },
                        onClick = {
                            showHandToolsMenu = false
                            onMulliganSeven()
                        }
                    )
                }
            }
        }
    }
}

// ============================================================================================
// 5. RIGHT-HAND ARENA COMMAND HUB (TOOLS, LIFE, MANA POOL, ZONES)
// ============================================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RightCommandHub(
    player: PlayerState,
    allPlayers: List<PlayerState>,
    turnNumber: Int,
    activePlayerId: String,
    topLibraryCard: CardInstance?,
    libraryCount: Int,
    graveyardCount: Int,
    exileCount: Int,
    commandCount: Int,
    sideboardCount: Int,
    actionLogCount: Int,
    canUndo: Boolean,
    isMultiplayer: Boolean,
    isGuestPeer: Boolean,
    canControlPhases: Boolean,
    isTargetSelectionActive: Boolean,
    onUndo: () -> Unit,
    unreadChatCount: Int = 0,
    onOpenChat: () -> Unit = {},
    onOpenTokenCreator: () -> Unit,
    onOpenDiceRoller: () -> Unit,
    onOpenActionLog: () -> Unit,
    onOpenThemePicker: () -> Unit,
    onOpenHelp: () -> Unit,
    onSetStartingPlayer: (String) -> Unit,
    onReturnToRoom: () -> Unit,
    onRestartMatch: () -> Unit,
    onRequestSync: () -> Unit,
    onConcedeToLog: () -> Unit,
    onExitToHome: () -> Unit,
    onLifeBadgePositioned: (LayoutCoordinates) -> Unit,
    onLifeBadgeTapped: () -> Unit,
    onLifeDelta: (Int) -> Unit,
    onOpenCountersModal: () -> Unit,
    onManaDelta: (String, Int) -> Unit,
    onClearManaPool: () -> Unit,
    onToggleManaPoolLock: () -> Unit,
    onUntapAll: () -> Unit,
    onNextStep: () -> Unit,
    onSendPriorityAlert: () -> Unit,
    onDrawOne: () -> Unit,
    onOpenDrawMillModal: () -> Unit,
    onSearchLibrary: () -> Unit,
    onScryTop: () -> Unit,
    onToggleRevealTopCard: () -> Unit,
    onShuffle: () -> Unit,
    onMillOne: () -> Unit,
    onInspectTopLibraryCard: (CardInstance) -> Unit,
    onOpenZoneBrowser: (GameZone) -> Unit,
    modifier: Modifier = Modifier
) {
    var showTopMenu by remember { mutableStateOf(false) }
    var showLibraryMenu by remember { mutableStateOf(false) }
    val undoEnabled = canUndo
    val tabletopPalette = LocalTabletopPalette.current

    Surface(
        color = tabletopPalette.hudSurface.copy(alpha = 0.93f),
        border = BorderStroke(1.dp, tabletopPalette.outlineVariant),
        modifier = modifier
            .width(150.dp)
            .fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScrollWithIndicator(rememberScrollState(), thickness = 2.5.dp)
                .padding(horizontal = 6.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. Top Utility Icon Strip (Undo, Chat, Menu)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                HubIconButton(
                    icon = ArenaIcons.Undo,
                    tint = if (undoEnabled) tabletopPalette.accentSecondary else tabletopPalette.outline,
                    enabled = undoEnabled,
                    onClick = onUndo,
                    modifier = Modifier.weight(1f)
                )
                HubIconButton(
                    icon = ArenaIcons.Chat,
                    tint = tabletopPalette.accentPrimary,
                    showBadge = unreadChatCount > 0,
                    onClick = onOpenChat,
                    modifier = Modifier.weight(1f)
                )
                Box(modifier = Modifier.weight(1f)) {
                    HubIconButton(
                        icon = ArenaIcons.Menu,
                        tint = Color.White,
                        onClick = { showTopMenu = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownMenu(
                        expanded = showTopMenu,
                        onDismissRequest = { showTopMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Controls & Help...") },
                            onClick = {
                                showTopMenu = false
                                onOpenHelp()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Playmat & Theme...") },
                            onClick = {
                                showTopMenu = false
                                onOpenThemePicker()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Action Log ($actionLogCount)") },
                            onClick = {
                                showTopMenu = false
                                onOpenActionLog()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Create Token...") },
                            onClick = {
                                showTopMenu = false
                                onOpenTokenCreator()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Dice & Coin Roller") },
                            onClick = {
                                showTopMenu = false
                                onOpenDiceRoller()
                            }
                        )
                        if (turnNumber <= 1 && allPlayers.size > 1) {
                            allPlayers.forEach { seat ->
                                val marker = if (seat.playerId == activePlayerId) "✓ " else ""
                                DropdownMenuItem(
                                    text = { Text("${marker}Turn 1: ${seat.name} First") },
                                    onClick = {
                                        showTopMenu = false
                                        onSetStartingPlayer(seat.playerId)
                                    }
                                )
                            }
                        }
                        if (isGuestPeer) {
                            DropdownMenuItem(
                                text = { Text("Re-Sync Board from Host") },
                                onClick = {
                                    showTopMenu = false
                                    onRequestSync()
                                }
                            )
                        } else {
                            if (isMultiplayer) {
                                DropdownMenuItem(
                                    text = { Text("Return to Room (Swap Decks)...") },
                                    onClick = {
                                        showTopMenu = false
                                        onReturnToRoom()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("New Game / Rematch...") },
                                onClick = {
                                    showTopMenu = false
                                    onRestartMatch()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Concede Match...") },
                            onClick = {
                                showTopMenu = false
                                onConcedeToLog()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Exit to Home...") },
                            onClick = {
                                showTopMenu = false
                                onExitToHome()
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // 2. Your Life & Player Counters Card (Tight [-5][-1] 40 [+1][+5])
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isTargetSelectionActive) ArenaCyanContainer else ArenaSurfaceContainerDark,
                border = BorderStroke(
                    width = if (isTargetSelectionActive) 1.8.dp else 1.dp,
                    color = if (isTargetSelectionActive) ArenaGold else ArenaCyan.copy(alpha = 0.55f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned(onLifeBadgePositioned)
                    .combinedClickable(
                        onClick = onLifeBadgeTapped,
                        onLongClick = onOpenCountersModal
                    )
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = player.name.uppercase(),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ArenaCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        val cmdDmg = player.commanderDamageReceived.values.sum()
                        Text(
                            text = buildString {
                                if (player.poisonCounters > 0) append("P:${player.poisonCounters} ")
                                if (cmdDmg > 0) append("C:$cmdDmg ")
                                if (player.stormCount > 0) append("S:${player.stormCount}")
                            }.trim().ifEmpty { "Counters ›" },
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = ArenaGold,
                            modifier = Modifier.clickable(onClick = onOpenCountersModal)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LifeStepPill("−5", ArenaCrimson) { onLifeDelta(-5) }
                            LifeStepPill("−1", ArenaCrimson) { onLifeDelta(-1) }
                        }
                        Text(
                            text = player.life.toString(),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LifeStepPill("+1", ArenaEmerald) { onLifeDelta(1) }
                            LifeStepPill("+5", ArenaEmerald) { onLifeDelta(5) }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // 3. Cockatrice Floating Mana Pool (`W U B R G C`) with +/- Controls & Phase/Turn Lock
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (player.manaPoolLocked) {
                    ArenaGoldContainer.copy(alpha = 0.24f)
                } else {
                    ArenaSurfaceLowDark
                },
                border = BorderStroke(
                    width = if (player.manaPoolLocked) 1.2.dp else 1.dp,
                    color = if (player.manaPoolLocked) ArenaGold.copy(alpha = 0.8f) else ArenaOutlineVariantDark
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "MANA POOL",
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (player.manaPoolLocked) ArenaGold else ArenaOnSurfaceVariantDark
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (player.totalFloatingMana > 0) {
                                Surface(
                                    onClick = onClearManaPool,
                                    shape = RoundedCornerShape(5.dp),
                                    color = ArenaCrimsonContainer.copy(alpha = 0.75f),
                                    border = BorderStroke(0.8.dp, ArenaCrimson.copy(alpha = 0.75f))
                                ) {
                                    Text(
                                        text = "Clr",
                                        fontSize = 7.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ArenaCrimson,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.5.dp)
                                    )
                                }
                            }
                            // Icon-only Lock / Unlock toggle pinned at the right edge
                            Surface(
                                onClick = onToggleManaPoolLock,
                                shape = RoundedCornerShape(5.dp),
                                color = if (player.manaPoolLocked) {
                                    ArenaGoldContainer
                                } else {
                                    ArenaSurfaceContainerDark
                                },
                                border = BorderStroke(
                                    0.8.dp,
                                    if (player.manaPoolLocked) ArenaGold else ArenaOutlineDark
                                )
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = if (player.manaPoolLocked) {
                                            ArenaIcons.Lock
                                        } else {
                                            ArenaIcons.Unlock
                                        },
                                        contentDescription = if (player.manaPoolLocked) {
                                            "Unlock mana pool"
                                        } else {
                                            "Lock mana pool"
                                        },
                                        tint = if (player.manaPoolLocked) ArenaGold else ArenaOnSurfaceVariantDark,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf("W", "U", "B", "R", "G", "C").forEach { sym ->
                            val count = player.manaPool[sym] ?: 0
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.width(20.dp)
                            ) {
                                // Tap pip to add +1 mana (long-press also decrements -1)
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .combinedClickable(
                                            onClick = { onManaDelta(sym, 1) },
                                            onLongClick = { if (count > 0) onManaDelta(sym, -1) }
                                        )
                                ) {
                                    ManaSymbolPip(symbol = sym, size = 17.dp)
                                }
                                Text(
                                    text = count.toString(),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (count > 0) ArenaGold else ArenaOnSurfaceVariantDark.copy(alpha = 0.45f)
                                )
                                // Dedicated -1 decrement button
                                Surface(
                                    onClick = { if (count > 0) onManaDelta(sym, -1) },
                                    enabled = count > 0,
                                    shape = RoundedCornerShape(4.dp),
                                    color = if (count > 0) {
                                        ArenaCrimsonContainer.copy(alpha = 0.85f)
                                    } else {
                                        ArenaSurfaceContainerDark.copy(alpha = 0.45f)
                                    },
                                    border = BorderStroke(
                                        0.7.dp,
                                        if (count > 0) ArenaCrimson.copy(alpha = 0.7f) else ArenaOutlineDark.copy(alpha = 0.45f)
                                    ),
                                    modifier = Modifier
                                        .width(19.dp)
                                        .height(15.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "−",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (count > 0) Color.White else ArenaOnSurfaceVariantDark.copy(alpha = 0.35f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // 4. Quick Turn & Untap / Priority Response Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    onClick = onUntapAll,
                    shape = RoundedCornerShape(8.dp),
                    color = ArenaSurfaceContainerDark,
                    border = BorderStroke(1.dp, ArenaOutlineDark),
                    modifier = Modifier
                        .weight(1f)
                        .height(26.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Untap", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
                Surface(
                    onClick = { if (canControlPhases) onNextStep() else onSendPriorityAlert() },
                    shape = RoundedCornerShape(8.dp),
                    color = ArenaGoldContainer,
                    border = BorderStroke(1.dp, ArenaGold),
                    modifier = Modifier
                        .weight(1f)
                        .height(26.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (canControlPhases) "Step ›" else "⚡ Response!",
                            fontSize = if (canControlPhases) 9.5.sp else 8.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ArenaGold
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // 5. Interactive Zone Cluster (Library: Double-Tap Draw 1, Single-Tap Menu + 2x2 CMD/GY/EX/SB)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ArenaCyanContainer.copy(alpha = 0.72f),
                        border = BorderStroke(1.2.dp, ArenaCyan.copy(alpha = 0.75f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = { showLibraryMenu = true },
                                onDoubleClick = onDrawOne,
                                onLongClick = { showLibraryMenu = true }
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    ArenaCardBackView(
                                        sleeveId = LocalCardSleeveId.current,
                                        cornerRadius = 3.dp,
                                        modifier = Modifier
                                            .width(17.dp)
                                            .aspectRatio(0.714f)
                                    )
                                    Column {
                                        Text(
                                            text = "LIBRARY",
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = ArenaCyan
                                        )
                                        Text(
                                            text = "2×Tap: Draw • Tap: Menu",
                                            fontSize = 7.sp,
                                            color = Color(0xFFBAE6FD)
                                        )
                                    }
                                }
                                Text(
                                    text = libraryCount.toString(),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }

                            if (player.revealTopOfLibrary && topLibraryCard != null) {
                                Surface(
                                    onClick = { onInspectTopLibraryCard(topLibraryCard) },
                                    shape = RoundedCornerShape(5.dp),
                                    color = ArenaSurfaceDark.copy(alpha = 0.85f)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 5.dp, vertical = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = ArenaIcons.Eye,
                                            contentDescription = null,
                                            tint = ArenaGold,
                                            modifier = Modifier.size(10.dp)
                                        )
                                        Text(
                                            text = topLibraryCard.name,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = ArenaGold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    DropdownMenu(
                        expanded = showLibraryMenu,
                        onDismissRequest = { showLibraryMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Search / Tutor Library") },
                            onClick = {
                                showLibraryMenu = false
                                onSearchLibrary()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Scry / Surveil Top X...") },
                            onClick = {
                                showLibraryMenu = false
                                onScryTop()
                            }
                        )
                        if (topLibraryCard != null) {
                            DropdownMenuItem(
                                text = { Text("Peek Top Card") },
                                onClick = {
                                    showLibraryMenu = false
                                    onInspectTopLibraryCard(topLibraryCard)
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (player.revealTopOfLibrary) {
                                        "✓ Play with Top Revealed"
                                    } else {
                                        "Play with Top Revealed"
                                    }
                                )
                            },
                            onClick = {
                                showLibraryMenu = false
                                onToggleRevealTopCard()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Draw / Mill / Exile X...") },
                            onClick = {
                                showLibraryMenu = false
                                onOpenDrawMillModal()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Mill Top Card") },
                            onClick = {
                                showLibraryMenu = false
                                onMillOne()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Shuffle Library") },
                            onClick = {
                                showLibraryMenu = false
                                onShuffle()
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ZoneCompactTile(
                        title = if (player.commanderTax > 0) "CMD +${player.commanderTax}" else "CMD",
                        count = commandCount,
                        accent = ArenaGold,
                        onClick = { onOpenZoneBrowser(GameZone.COMMAND) },
                        modifier = Modifier.weight(1f)
                    )
                    ZoneCompactTile(
                        title = "GY",
                        count = graveyardCount,
                        accent = ArenaOnSurfaceVariantDark,
                        onClick = { onOpenZoneBrowser(GameZone.GRAVEYARD) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ZoneCompactTile(
                        title = "EXILE",
                        count = exileCount,
                        accent = Color(0xFFC084FC),
                        onClick = { onOpenZoneBrowser(GameZone.EXILE) },
                        modifier = Modifier.weight(1f)
                    )
                    ZoneCompactTile(
                        title = "SIDE",
                        count = sideboardCount,
                        accent = ArenaEmerald,
                        onClick = { onOpenZoneBrowser(GameZone.SIDEBOARD) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun HubIconButton(
    icon: ImageVector,
    tint: Color,
    enabled: Boolean = true,
    showBadge: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        color = ArenaSurfaceContainerDark,
        border = BorderStroke(1.dp, ArenaOutlineVariantDark),
        modifier = modifier.height(26.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
            if (showBadge) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 3.dp, end = 4.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(ArenaCrimson)
                )
            }
        }
    }
}

@Composable
private fun LifeStepPill(
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = accent,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun ZoneCompactTile(
    title: String,
    count: Int,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = ArenaSurfaceContainerDark,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier.height(26.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp)
        ) {
            Text(
                text = title,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1
            )
            Text(
                text = count.toString(),
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
        }
    }
}

// ============================================================================================
// 6. LIFO STACK OVERLAY & TARGETING ARROWS CANVAS
// ============================================================================================

@Composable
private fun StackOverlayDrawer(
    stackCards: List<CardInstance>,
    viewerPlayerId: String,
    isMultiplayer: Boolean,
    onCardPositioned: (String, LayoutCoordinates) -> Unit,
    onResolveSmart: (CardInstance) -> Unit,
    onMoveCard: (CardInstance, GameZone) -> Unit,
    onCloneStackCard: (CardInstance) -> Unit,
    onTargetFromStackCard: (CardInstance) -> Unit,
    onInspectCard: (CardInstance) -> Unit,
    modifier: Modifier = Modifier
) {
    val lifoCards = remember(stackCards) { stackCards.asReversed() }
    val topCard = lifoCards.first()
    val canControlTop = !isMultiplayer || topCard.controllerId == viewerPlayerId

    Surface(
        modifier = modifier
            .width(228.dp)
            .onGloballyPositioned { coords -> onCardPositioned(topCard.instanceId, coords) },
        shape = RoundedCornerShape(14.dp),
        color = ArenaSurfaceDark.copy(alpha = 0.96f),
        border = BorderStroke(1.5.dp, ArenaCyan),
        shadowElevation = 12.dp
    ) {
        Column(
            modifier = Modifier.padding(9.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(ArenaIcons.Layers, contentDescription = null, tint = ArenaCyan, modifier = Modifier.size(13.dp))
                    Text(
                        text = "THE STACK (${stackCards.size})",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ArenaCyan
                    )
                }
                Text(
                    text = "Inspect ›",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = ArenaGold,
                    modifier = Modifier.clickable { onInspectCard(topCard) }
                )
            }

            CardNameAndManaHeader(
                modifier = Modifier.fillMaxWidth(),
                horizontalGap = 6.dp,
                minNameWidth = 72.dp,
                name = {
                    Text(
                        text = topCard.name,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                mana = {
                    ManaCostPipsRow(manaCost = topCard.manaCost, pipSize = 12.dp)
                }
            )

            if (canControlTop) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    HudCompactChip(
                        label = "Resolve ✓",
                        accent = ArenaEmerald,
                        filled = true,
                        onClick = { onResolveSmart(topCard) }
                    )
                    HudCompactChip(
                        label = "Counter (GY)",
                        accent = ArenaCrimson,
                        onClick = { onMoveCard(topCard, GameZone.GRAVEYARD) }
                    )
                    HudCompactChip(
                        label = "Target →",
                        accent = ArenaGold,
                        onClick = { onTargetFromStackCard(topCard) }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    HudCompactChip("→ Board", ArenaCyan, onClick = { onMoveCard(topCard, GameZone.BATTLEFIELD) })
                    HudCompactChip("Bounce", ArenaOnSurfaceVariantDark, onClick = { onMoveCard(topCard, GameZone.HAND) })
                    HudCompactChip("Exile", Color(0xFFC084FC), onClick = { onMoveCard(topCard, GameZone.EXILE) })
                    HudCompactChip("Copy", ArenaGold, onClick = { onCloneStackCard(topCard) })
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ArenaStatusPill(text = "Opponent's Spell", color = ArenaCrimson)
                    HudCompactChip("Copy Spell", ArenaGold, onClick = { onCloneStackCard(topCard) })
                }
            }

            if (lifoCards.size > 1) {
                HorizontalDivider(color = ArenaOutlineVariantDark)
                lifoCards.drop(1).take(3).forEachIndexed { idx, queued ->
                    Text(
                        text = "${lifoCards.size - 1 - idx}. ${queued.name}",
                        fontSize = 9.sp,
                        color = ArenaOnSurfaceVariantDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { coords -> onCardPositioned(queued.instanceId, coords) }
                            .clickable { onInspectCard(queued) }
                    )
                }
            }
        }
    }
}

// ============================================================================================
// POD SPLIT & TAP-TO-FOCUS ZOOM OPPONENT PANELS (3-4 PLAYER MULTIPLAYER)
// ============================================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PodFocusSwitcherStrip(
    allOpponents: List<PlayerState>,
    focusedOpponentId: String,
    activeTurnPlayerId: String,
    concededPlayerIds: Set<String>,
    awayPlayerIds: Set<String> = emptySet(),
    battlefieldCountByPlayer: (String) -> Int,
    handCountByPlayer: (String) -> Int,
    isTargetSelectionActive: Boolean,
    onExitFocusToPodSplit: () -> Unit,
    onFocusOpponent: (PlayerState) -> Unit,
    onOpponentPillPositioned: (String, LayoutCoordinates) -> Unit,
    onTargetOpponentLife: (PlayerState) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScrollWithIndicator(rememberScrollState(), thickness = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Zoom back out to side-by-side Pod Split view (preserves targeting mode!)
        Surface(
            onClick = onExitFocusToPodSplit,
            shape = RoundedCornerShape(7.dp),
            color = ArenaCyanContainer,
            border = BorderStroke(1.dp, ArenaCyan.copy(alpha = 0.75f))
        ) {
            Text(
                text = "⊞ All Boards",
                fontSize = 9.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ArenaCyan,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
            )
        }

        allOpponents.forEach { seat ->
            val isFocused = seat.playerId == focusedOpponentId
            val isActive = seat.playerId == activeTurnPlayerId
            val isConceded = seat.playerId in concededPlayerIds
            val isAway = !isConceded && seat.playerId in awayPlayerIds
            val accent = seatAccentColor(seat.seatColorIndex)
            val boardCount = battlefieldCountByPlayer(seat.playerId)
            val handCount = handCountByPlayer(seat.playerId)

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isFocused) accent.copy(alpha = 0.24f) else ArenaSurfaceContainerDark,
                border = BorderStroke(
                    width = if (isFocused || isActive) 1.5.dp else 1.dp,
                    color = when {
                        isFocused -> accent
                        isActive -> accent.copy(alpha = 0.75f)
                        else -> ArenaOutlineVariantDark
                    }
                ),
                modifier = Modifier
                    .graphicsLayer { alpha = if (isConceded) 0.55f else 1f }
                    .onGloballyPositioned { coords -> onOpponentPillPositioned(seat.playerId, coords) }
                    .clickable { onFocusOpponent(seat) }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Text(
                        text = when {
                            isConceded -> "🏳️ ${seat.name}"
                            isAway -> "⏳ ${seat.name}"
                            else -> seat.name
                        },
                        fontSize = 9.5.sp,
                        fontWeight = if (isFocused) FontWeight.ExtraBold else FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    // Direct Targetable Life Pill (taps target opponent during arrow mode, or switches focus)
                    Surface(
                        onClick = { onTargetOpponentLife(seat) },
                        shape = RoundedCornerShape(5.dp),
                        color = if (isTargetSelectionActive) ArenaCrimsonContainer else ArenaSurfaceDark,
                        border = BorderStroke(
                            width = if (isTargetSelectionActive) 1.dp else 0.5.dp,
                            color = if (isTargetSelectionActive) ArenaGold else accent.copy(alpha = 0.55f)
                        )
                    ) {
                        Text(
                            text = "♥${seat.life}",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                    Text(
                        text = "B:$boardCount H:$handCount",
                        fontSize = 8.sp,
                        color = ArenaOnSurfaceVariantDark,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PodSplitOpponentPanel(
    opponent: PlayerState,
    battlefieldCards: List<CardInstance>,
    topLibraryCard: CardInstance?,
    commandCount: Int,
    libraryCount: Int,
    handCount: Int,
    graveyardCount: Int,
    exileCount: Int,
    isActiveTurn: Boolean,
    isConceded: Boolean,
    isAway: Boolean,
    hasPriorityAlert: Boolean,
    isMultiplayer: Boolean,
    isTargetSelectionActive: Boolean,
    isSelectionHighlight: Boolean,
    arrowCardIds: Set<String>,
    onZoomFocus: () -> Unit,
    onLifeBadgePositioned: (LayoutCoordinates) -> Unit,
    onLifeBadgeTapped: () -> Unit,
    onLifeDelta: (Int) -> Unit,
    onOpenCountersModal: () -> Unit,
    onInspectRevealedTopCard: (CardInstance) -> Unit,
    onOpenZone: (GameZone) -> Unit,
    onTapCard: (CardInstance) -> Unit,
    onLongPressCard: (CardInstance) -> Unit,
    onCardPositioned: (String, LayoutCoordinates) -> Unit,
    rootCoordinatesProvider: () -> LayoutCoordinates?,
    onStartArrowDrag: (String, Offset) -> Unit,
    onUpdateArrowDrag: (Offset) -> Unit,
    onEndArrowDrag: (String, Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    val seatAccent = seatAccentColor(opponent.seatColorIndex)
    val cmdTotal = opponent.commanderDamageReceived.values.sum()

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF101827).copy(alpha = if (isConceded) 0.50f else 0.88f),
        border = BorderStroke(
            width = if (isActiveTurn) 1.8.dp else 1.dp,
            color = when {
                isConceded -> ArenaOutlineVariantDark
                hasPriorityAlert -> ArenaGold
                isActiveTurn -> seatAccent
                else -> seatAccent.copy(alpha = 0.40f)
            }
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 3.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Compact Pod Mini-Header: Seat Dot + Name + Life (Targetable) + Zoom Focus Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isConceded) ArenaOutlineDark else seatAccent)
                    )
                    Text(
                        text = opponent.name,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isConceded) ArenaOnSurfaceVariantDark else Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isActiveTurn && !isConceded) {
                        Text(
                            text = "TURN",
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = seatAccent
                        )
                    } else if (isConceded) {
                        Text(
                            text = "OUT",
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = ArenaOnSurfaceVariantDark
                        )
                    } else if (hasPriorityAlert) {
                        Text(
                            text = "⚡",
                            fontSize = 9.sp,
                            color = ArenaGold
                        )
                    }
                    if (isAway && !isConceded) {
                        Text(
                            text = "⏳ Away",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ArenaGold
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Targetable Life Pill
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = if (isTargetSelectionActive) ArenaCrimsonContainer else ArenaSurfaceContainerDark,
                        border = BorderStroke(
                            width = if (isTargetSelectionActive) 1.4.dp else 1.dp,
                            color = if (isTargetSelectionActive) ArenaGold else seatAccent.copy(alpha = 0.65f)
                        ),
                        modifier = Modifier
                            .onGloballyPositioned(onLifeBadgePositioned)
                            .combinedClickable(
                                onClick = onLifeBadgeTapped,
                                onLongClick = onOpenCountersModal
                            )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                        ) {
                            if (!isMultiplayer) {
                                Text(
                                    text = "−",
                                    fontSize = 10.sp,
                                    color = ArenaCrimson,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.clickable { onLifeDelta(-1) }
                                )
                            }
                            Icon(
                                imageVector = ArenaIcons.Heart,
                                contentDescription = null,
                                tint = ArenaCrimson,
                                modifier = Modifier.size(9.dp)
                            )
                            Text(
                                text = opponent.life.toString(),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            if (!isMultiplayer) {
                                Text(
                                    text = "+",
                                    fontSize = 10.sp,
                                    color = ArenaEmerald,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.clickable { onLifeDelta(1) }
                                )
                            }
                        }
                    }

                    // Tap-to-Focus Zoom Button (keeps targeting active!)
                    Surface(
                        onClick = onZoomFocus,
                        shape = RoundedCornerShape(6.dp),
                        color = seatAccent.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, seatAccent.copy(alpha = 0.65f))
                    ) {
                        Text(
                            text = "⤢",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = seatAccent,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            // Ultra-compact Zone & Counter Ticker Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScrollWithIndicator(rememberScrollState(), thickness = 1.5.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (topLibraryCard != null) {
                    HudCompactChip(
                        label = "Top:${topLibraryCard.name.take(8)}",
                        accent = ArenaGold,
                        onClick = { onInspectRevealedTopCard(topLibraryCard) }
                    )
                }
                if (opponent.poisonCounters > 0 || cmdTotal > 0) {
                    HudCompactChip(
                        label = buildString {
                            if (opponent.poisonCounters > 0) append("P:${opponent.poisonCounters} ")
                            if (cmdTotal > 0) append("C:$cmdTotal")
                        }.trim(),
                        accent = ArenaGold,
                        onClick = onOpenCountersModal
                    )
                }
                HudCompactChip("CMD $commandCount", ArenaGold, onClick = { onOpenZone(GameZone.COMMAND) })
                HudCompactChip("H $handCount", ArenaOnSurfaceVariantDark, onClick = { onOpenZone(GameZone.HAND) })
                HudCompactChip("L $libraryCount", ArenaCyan, onClick = { onOpenZone(GameZone.LIBRARY) })
                HudCompactChip("GY $graveyardCount", ArenaOnSurfaceVariantDark, onClick = { onOpenZone(GameZone.GRAVEYARD) })
                HudCompactChip("Ex $exileCount", Color(0xFFC084FC), onClick = { onOpenZone(GameZone.EXILE) })
            }

            // Compact 2-Lane Opponent Battlefield (Backline + Frontline)
            PlaymatBattlefieldLane(
                laneTitle = "LANDS",
                cards = battlefieldCards.filter { it.row == BattlefieldRow.BACKLINE },
                allControllerBattlefield = battlefieldCards,
                arrowCardIds = arrowCardIds,
                splitLandsAndOthers = true,
                isSelectionHighlight = isSelectionHighlight,
                cardHeight = 44.dp,
                onTapCard = onTapCard,
                onLongPressCard = onLongPressCard,
                onCardPositioned = onCardPositioned,
                rootCoordinatesProvider = rootCoordinatesProvider,
                onStartArrowDrag = onStartArrowDrag,
                onUpdateArrowDrag = onUpdateArrowDrag,
                onEndArrowDrag = onEndArrowDrag,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )

            PlaymatBattlefieldLane(
                laneTitle = "FRONT",
                cards = battlefieldCards.filter { it.row == BattlefieldRow.FRONTLINE },
                allControllerBattlefield = battlefieldCards,
                arrowCardIds = arrowCardIds,
                splitLandsAndOthers = false,
                isSelectionHighlight = isSelectionHighlight,
                cardHeight = 46.dp,
                onTapCard = onTapCard,
                onLongPressCard = onLongPressCard,
                onCardPositioned = onCardPositioned,
                rootCoordinatesProvider = rootCoordinatesProvider,
                onStartArrowDrag = onStartArrowDrag,
                onUpdateArrowDrag = onUpdateArrowDrag,
                onEndArrowDrag = onEndArrowDrag,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    }
}

@Composable
private fun TargetingArrowsCanvasOverlay(
    arrows: List<TargetingArrow>,
    targetBoundsInRoot: Map<String, Rect>,
    visibleCardIds: Set<String>,
    cardControllerById: Map<String, String>,
    activeDragSourceId: String?,
    activeDragEndOffset: Offset?,
    activeDragColor: Color,
    modifier: Modifier = Modifier
) {
    fun resolveEndpointRect(endpointId: String): Rect? {
        if (endpointId.startsWith("PLAYER_")) {
            return targetBoundsInRoot[endpointId]
        }
        if (endpointId in visibleCardIds) {
            return targetBoundsInRoot[endpointId]
        }
        // Fallback: card belongs to a currently non-focused opponent — anchor arrow to their Pod Switcher pill
        val controllerId = cardControllerById[endpointId] ?: return null
        return targetBoundsInRoot["PLAYER_$controllerId"]
    }

    Canvas(modifier = modifier) {
        for (arrow in arrows) {
            val startRect = resolveEndpointRect(arrow.sourceCardId) ?: continue
            val endRect = resolveEndpointRect(arrow.targetId) ?: continue
            drawCurvedTargetingArrow(
                start = startRect.center,
                end = endRect.center,
                color = Color(arrow.colorHex)
            )
        }

        if (activeDragSourceId != null && activeDragEndOffset != null) {
            val startRect = resolveEndpointRect(activeDragSourceId)
            if (startRect != null) {
                drawCurvedTargetingArrow(
                    start = startRect.center,
                    end = activeDragEndOffset,
                    color = activeDragColor
                )
            }
        }
    }
}

private fun DrawScope.drawCurvedTargetingArrow(
    start: Offset,
    end: Offset,
    color: Color
) {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val dist = hypot(dx, dy)
    if (dist < 12f) return

    val midX = (start.x + end.x) * 0.5f
    val midY = (start.y + end.y) * 0.5f
    val normalX = -dy / dist
    val normalY = dx / dist
    val curveLift = (dist * 0.15f).coerceIn(16f, 60f)
    val control = Offset(midX + normalX * curveLift, midY + normalY * curveLift)

    val path = Path().apply {
        moveTo(start.x, start.y)
        quadraticTo(control.x, control.y, end.x, end.y)
    }

    drawPath(
        path = path,
        color = Color.Black.copy(alpha = 0.70f),
        style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
    )
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
    )

    drawCircle(
        color = color,
        radius = 4.5.dp.toPx(),
        center = start
    )

    val tangentAngle = atan2(end.y - control.y, end.x - control.x)
    val headLength = 14.dp.toPx()
    val headSpreadRad = Math.toRadians(27.0).toFloat()

    val wing1 = Offset(
        x = end.x - headLength * cos(tangentAngle - headSpreadRad),
        y = end.y - headLength * sin(tangentAngle - headSpreadRad)
    )
    val wing2 = Offset(
        x = end.x - headLength * cos(tangentAngle + headSpreadRad),
        y = end.y - headLength * sin(tangentAngle + headSpreadRad)
    )

    val headPath = Path().apply {
        moveTo(end.x, end.y)
        lineTo(wing1.x, wing1.y)
        lineTo(wing2.x, wing2.y)
        close()
    }
    drawPath(path = headPath, color = Color.Black.copy(alpha = 0.7f), style = Stroke(width = 3.dp.toPx()))
    drawPath(path = headPath, color = color)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
