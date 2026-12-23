package com.omnislate.app.ui.tabletop

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.BattlefieldVisualGroup
import com.omnislate.app.ui.groupBattlefieldCards
import com.omnislate.app.ui.horizontalScrollWithIndicator
import com.omnislate.app.ui.partitionBacklineCards
import com.omnislate.app.ui.practice.practiceTarget
import com.omnislate.app.ui.practice.LocalPracticeTargets
import com.omnislate.app.ui.practice.practiceControl
import com.omnislate.app.ui.theme.ArenaBgDark
import com.omnislate.app.ui.theme.ArenaCrimson
import com.omnislate.app.ui.theme.ArenaCrimsonContainer
import com.omnislate.app.ui.theme.ArenaCyan
import com.omnislate.app.ui.theme.ArenaCyanContainer
import com.omnislate.app.ui.theme.ArenaEmerald
import com.omnislate.app.ui.theme.ArenaGold
import com.omnislate.app.ui.theme.ArenaGoldContainer
import com.omnislate.app.ui.theme.ArenaOnSurfaceVariantDark
import com.omnislate.app.ui.theme.ArenaOutlineDark
import com.omnislate.app.ui.theme.ArenaSurfaceContainerDark
import com.omnislate.app.ui.theme.ArenaSurfaceHighDark
import com.omnislate.app.ui.theme.LocalTabletopPalette

@Composable
internal fun PlaymatBattlefieldLane(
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
    val practice = LocalPracticeTargets.current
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
            .practiceTarget(if (practice != null) card.practiceControl() else null)
            .clip(RoundedCornerShape(6.dp))
            .background(ArenaSurfaceContainerDark)
            .border(
                width = if (card.isToken || card.doesNotUntap || isAttachedSubCard) 1.5.dp else 1.dp,
                color = frameColor,
                shape = RoundedCornerShape(6.dp)
            )
            .combinedClickable(
                onClick = onTap,
                onLongClick = { if (practice == null) onLongPress() else practice.inspectedCard = card }
            )
    ) {
        ReadableCardFace(card)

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
        val cardAnnotation = card.annotation
        if (!cardAnnotation.isNullOrBlank()) {
            Surface(
                color = ArenaGoldContainer.copy(alpha = 0.92f),
                shape = RoundedCornerShape(3.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(2.dp)
            ) {
                Text(
                    text = cardAnnotation,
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
