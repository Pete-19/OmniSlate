package com.omnislate.app.ui.tabletop

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnislate.app.ui.CardArtwork
import com.omnislate.app.game.model.BattlefieldRow
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.ArenaInlinePagerControl
import com.omnislate.app.ui.ArenaStatusPill
import com.omnislate.app.ui.ManaCostPipsRow
import com.omnislate.app.ui.OracleTextWithInlineMana
import com.omnislate.app.ui.performArenaClickHaptic
import com.omnislate.app.ui.theme.ArenaCardBackView
import com.omnislate.app.ui.theme.ArenaCrimson
import com.omnislate.app.ui.theme.ArenaCyan
import com.omnislate.app.ui.theme.ArenaEmerald
import com.omnislate.app.ui.theme.ArenaGold
import com.omnislate.app.ui.theme.ArenaOnSurfaceVariantDark
import com.omnislate.app.ui.theme.ArenaOutlineDark
import com.omnislate.app.ui.theme.ArenaOutlineVariantDark
import com.omnislate.app.ui.theme.ArenaSurfaceContainerDark
import com.omnislate.app.ui.theme.ArenaSurfaceDark
import com.omnislate.app.ui.theme.ArenaSurfaceHighDark
import com.omnislate.app.ui.theme.ArenaSurfaceLowDark
import com.omnislate.app.ui.theme.LocalCardSleeveId
import com.omnislate.app.ui.verticalScrollWithIndicator
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CardInspectorSheet(
    card: CardInstance,
    siblingCards: List<CardInstance> = listOf(card),
    onSelectCard: (CardInstance) -> Unit = {},
    players: List<PlayerState>,
    viewerPlayerId: String,
    isMultiplayer: Boolean,
    ownerRevealsTopCard: Boolean = false,
    isTopOfLibrary: Boolean = false,
    hasAttachedArrows: Boolean,
    attachedHostName: String?,
    alignment: Alignment,
    onDismiss: () -> Unit,
    onReadCard: () -> Unit,
    onToggleTap: () -> Unit,
    onStartTargetingFromCard: () -> Unit,
    onRemoveArrowsFromCard: () -> Unit,
    onStartAttachFromCard: () -> Unit,
    onDetachCard: () -> Unit,
    onModifyCounter: (String, Int) -> Unit,
    onAdjustTempPt: (Int, Int, Boolean) -> Unit,
    onToggleDoesNotUntap: () -> Unit,
    onSetAnnotation: (String?) -> Unit,
    onTransformOrFlip: (toggleFaceDown: Boolean) -> Unit,
    onCloneCard: () -> Unit,
    onSpawnLinkedToken: () -> Unit,
    onToggleRow: () -> Unit,
    onGiveControlTo: (String) -> Unit,
    onRequestControl: () -> Unit = {},
    onRevealCard: () -> Unit = {},
    onMoveToZone: (targetZone: GameZone, enterTapped: Boolean, toBottom: Boolean, isFaceDown: Boolean, libraryOffset: Int?) -> Unit
) {
    val activeSiblings = remember(siblingCards, card.instanceId) {
        if (siblingCards.any { it.instanceId == card.instanceId }) siblingCards else listOf(card)
    }
    val currentIndex = remember(activeSiblings, card.instanceId) {
        activeSiblings.indexOfFirst { it.instanceId == card.instanceId }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = currentIndex) { activeSiblings.size }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(currentIndex) {
        if (pagerState.currentPage != currentIndex && currentIndex in activeSiblings.indices) {
            pagerState.scrollToPage(currentIndex)
        }
    }
    LaunchedEffect(pagerState.currentPage) {
        val target = activeSiblings.getOrNull(pagerState.currentPage)
        if (target != null && target.instanceId != card.instanceId) {
            onSelectCard(target)
        }
    }

    val canSeeIdentity = card.canViewerSeeIdentity(
        viewerPlayerId = viewerPlayerId,
        isMultiplayer = isMultiplayer,
        ownerRevealsTopCard = ownerRevealsTopCard,
        isTopOfLibrary = isTopOfLibrary
    )
    val canControlCard = !isMultiplayer || card.controllerId == viewerPlayerId
    val maskedTitle = if (card.zone == GameZone.BATTLEFIELD) {
        "Face-Down Permanent"
    } else {
        "Face-Down Exiled Card"
    }
    val displayTitle = when {
        !canSeeIdentity -> maskedTitle
        card.isFaceDown -> "Face-Down (${card.name})"
        else -> card.name
    }

    var noteDraft by remember(card.instanceId, card.annotation) {
        mutableStateOf(card.annotation.orEmpty())
    }
    var customCounterName by remember(card.instanceId) { mutableStateOf("") }
    var showNoteEditor by remember(card.instanceId) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                indication = null,
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            ) { onDismiss() }
            .padding(8.dp)
    ) {
        Surface(
            modifier = Modifier
                .align(alignment)
                .widthIn(min = 530.dp, max = 660.dp)
                .fillMaxWidth(0.78f)
                .fillMaxHeight(0.96f)
                .clickable(
                    indication = null,
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                ) { /* consume tap inside inspector sheet */ },
            shape = RoundedCornerShape(18.dp),
            color = ArenaSurfaceDark.copy(alpha = 0.98f),
            border = BorderStroke(1.5.dp, ArenaCyan.copy(alpha = 0.65f)),
            shadowElevation = 16.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Left Column: High-Res Card Art (with HorizontalPager swipe) + Core Status + Oracle Text Preview
                Column(
                    modifier = Modifier
                        .width(152.dp)
                        .fillMaxHeight()
                        .verticalScrollWithIndicator(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HorizontalPager(
                        state = pagerState,
                        pageSpacing = 8.dp,
                        modifier = Modifier
                            .width(142.dp)
                            .aspectRatio(0.714f)
                    ) { pageIdx ->
                        val pageCard = activeSiblings.getOrElse(pageIdx) { card }
                        val pageCanSee = pageCard.canViewerSeeIdentity(
                            viewerPlayerId = viewerPlayerId,
                            isMultiplayer = isMultiplayer,
                            ownerRevealsTopCard = ownerRevealsTopCard,
                            isTopOfLibrary = isTopOfLibrary && pageCard.instanceId == card.instanceId
                        )
                        val previewUri = if (pageCanSee) {
                            if (pageCard.isFaceDown) pageCard.imageUri else pageCard.activeImageUri
                        } else {
                            null
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(ArenaSurfaceHighDark)
                                .border(
                                    width = 1.dp,
                                    color = if (pageCard.isToken && pageCanSee) ArenaGold else ArenaOutlineDark,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .then(
                                    if (pageCanSee) Modifier.clickable(onClick = onReadCard) else Modifier
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!pageCanSee || pageCard.isFaceDown) {
                                ArenaCardBackView(
                                    sleeveId = LocalCardSleeveId.current,
                                    label = if (!pageCanSee) maskedTitle else "Face-Down Card",
                                    subLabel = if (pageCard.isFaceDown && pageCard.zone == GameZone.BATTLEFIELD) {
                                        "2/2 Creature"
                                    } else {
                                        "Hidden Identity"
                                    },
                                    cornerRadius = 10.dp,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else CardArtwork(previewUri, pageCard.name) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.SpaceBetween,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = pageCard.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        textAlign = TextAlign.Center
                                    )
                                    ManaCostPipsRow(manaCost = pageCard.manaCost, pipSize = 14.dp)
                                    Text(
                                        text = pageCard.typeLine,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ArenaOnSurfaceVariantDark,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        if (canSeeIdentity && !card.isFaceDown) {
                            ManaCostPipsRow(manaCost = card.manaCost, pipSize = 14.dp)
                        }
                        card.formattedPowerToughness()?.let { pt ->
                            ArenaStatusPill(text = pt, color = ArenaGold)
                        }
                    }

                    if (canSeeIdentity) {
                        FilledTonalButton(
                            onClick = onReadCard,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(30.dp)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Eye,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text("Oracle Text", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (canSeeIdentity && !card.oracleText.isNullOrBlank() && !card.isFaceDown) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ArenaSurfaceLowDark,
                            border = BorderStroke(1.dp, ArenaOutlineVariantDark),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OracleTextWithInlineMana(
                                oracleText = card.oracleText,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                textColor = Color(0xFFE2E8F0),
                                modifier = Modifier.padding(6.dp)
                            )
                        }
                    }
                }

                // Right Column: Sticky Header (with inline pager control tucked between zone tag and Close) + Scrollable Card Inspector Controls
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ArenaStatusPill(text = card.zone.displayName, color = ArenaCyan)
                            if (!canControlCard) {
                                ArenaStatusPill(text = "Opponent Read-Only", color = ArenaGold, icon = ArenaIcons.Lock)
                            }
                            if (card.doesNotUntap) {
                                ArenaStatusPill(text = "No Untap", color = ArenaCrimson, icon = ArenaIcons.Lock)
                            }
                        }

                        if (activeSiblings.size > 1) {
                            ArenaInlinePagerControl(
                                currentIndex = pagerState.currentPage,
                                totalCount = activeSiblings.size,
                                accentColor = ArenaCyan,
                                onSelectPage = { page ->
                                    val clamped = page.coerceIn(0, activeSiblings.size - 1)
                                    onSelectCard(activeSiblings[clamped])
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(clamped)
                                    }
                                }
                            )
                        }

                        InspectorChipButton(
                            label = "Close ✕",
                            accent = ArenaOnSurfaceVariantDark,
                            onClick = onDismiss
                        )
                    }

                    HorizontalDivider(color = ArenaOutlineVariantDark)

                    val controlsScrollState = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScrollWithIndicator(controlsScrollState)
                            .padding(end = 6.dp, bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!canControlCard) {
                            if (!card.annotation.isNullOrBlank()) {
                                ArenaStatusPill(text = "Note: ${card.annotation}", color = ArenaGold)
                            }
                            if (card.zone == GameZone.BATTLEFIELD && card.counters.isNotEmpty()) {
                                InspectorSectionLabel("ACTIVE COUNTERS")
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    card.counters.forEach { (type, value) ->
                                        ArenaStatusPill(text = "$type: $value", color = ArenaCyan)
                                    }
                                }
                            }
                            if (!canSeeIdentity) {
                                Text(
                                    text = "This card is face-down. Its name, mana cost, and rules text are hidden.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ArenaOnSurfaceVariantDark
                                )
                            }
                            if (card.zone == GameZone.BATTLEFIELD ||
                                (canSeeIdentity && card.zone != GameZone.LIBRARY && card.zone != GameZone.HAND)
                            ) {
                                InspectorSectionLabel("LEGAL MULTIPLAYER ACTIONS")
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (card.zone == GameZone.BATTLEFIELD) {
                                        InspectorChipButton(
                                            label = "Request Control (Steal)",
                                            accent = ArenaGold,
                                            filled = true,
                                            onClick = onRequestControl
                                        )
                                    }
                                    if (canSeeIdentity && card.zone != GameZone.LIBRARY && card.zone != GameZone.HAND) {
                                        InspectorChipButton(
                                            label = "Clone Copy (To Your Board)",
                                            accent = ArenaCyan,
                                            onClick = onCloneCard
                                        )
                                    }
                                    if (hasAttachedArrows) {
                                        InspectorChipButton(
                                            label = "Clear Arrows",
                                            accent = ArenaCrimson,
                                            onClick = onRemoveArrowsFromCard
                                        )
                                    }
                                }
                            }
                        } else {
                            InspectorSectionLabel(
                                if (card.zone == GameZone.BATTLEFIELD) "BOARD & COMBAT" else "PLAY & CARD ACTIONS"
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (card.zone == GameZone.BATTLEFIELD) {
                                    InspectorChipButton(
                                        label = if (card.isTapped) "Untap" else "Tap",
                                        accent = ArenaGold,
                                        onClick = onToggleTap
                                    )
                                    InspectorChipButton(
                                        label = "Target →",
                                        accent = ArenaCrimson,
                                        onClick = onStartTargetingFromCard
                                    )
                                    if (hasAttachedArrows) {
                                        InspectorChipButton(
                                            label = "Clear Arrows",
                                            accent = ArenaCrimson,
                                            onClick = onRemoveArrowsFromCard
                                        )
                                    }
                                    InspectorChipButton(
                                        label = if (attachedHostName != null) "Re-Attach →" else "Attach To →",
                                        accent = ArenaCyan,
                                        onClick = onStartAttachFromCard
                                    )
                                    if (card.attachedToCardId != null) {
                                        InspectorChipButton(
                                            label = "Unattach",
                                            accent = ArenaGold,
                                            onClick = onDetachCard
                                        )
                                    }
                                    InspectorChipButton(
                                        label = if (card.doesNotUntap) "Unlock Untap" else "Do Not Untap",
                                        accent = if (card.doesNotUntap) ArenaEmerald else ArenaOnSurfaceVariantDark,
                                        onClick = onToggleDoesNotUntap
                                    )
                                    InspectorChipButton(
                                        label = if (card.row == BattlefieldRow.FRONTLINE) "→ Backline" else "→ Frontline",
                                        accent = ArenaOnSurfaceVariantDark,
                                        onClick = onToggleRow
                                    )
                                } else {
                                    InspectorChipButton(
                                        label = "Play to Board",
                                        accent = ArenaEmerald,
                                        filled = true,
                                        onClick = { onMoveToZone(GameZone.BATTLEFIELD, false, false, false, null) }
                                    )
                                    InspectorChipButton(
                                        label = "Play Tapped",
                                        accent = ArenaGold,
                                        onClick = { onMoveToZone(GameZone.BATTLEFIELD, true, false, false, null) }
                                    )
                                    if (card.zone != GameZone.STACK) {
                                        InspectorChipButton(
                                            label = "Cast to Stack",
                                            accent = ArenaCyan,
                                            onClick = { onMoveToZone(GameZone.STACK, false, false, false, null) }
                                        )
                                    }
                                    InspectorChipButton(
                                        label = "Play Face-Down",
                                        accent = ArenaOnSurfaceVariantDark,
                                        onClick = { onMoveToZone(GameZone.BATTLEFIELD, false, false, true, null) }
                                    )
                                }

                                if (card.zone == GameZone.HAND || card.zone == GameZone.LIBRARY || card.isFaceDown) {
                                    InspectorChipButton(
                                        label = "Reveal Card",
                                        accent = ArenaGold,
                                        onClick = onRevealCard
                                    )
                                }
                                if (card.zone == GameZone.BATTLEFIELD) {
                                    InspectorChipButton(
                                        label = "Clone Copy",
                                        accent = ArenaCyan,
                                        onClick = onCloneCard
                                    )
                                }
                                InspectorChipButton(
                                    label = "+ Linked Token",
                                    accent = ArenaGold,
                                    onClick = onSpawnLinkedToken
                                )
                                if (card.backImageUri != null) {
                                    InspectorChipButton(
                                        label = "Transform DFC",
                                        accent = ArenaGold,
                                        onClick = { onTransformOrFlip(false) }
                                    )
                                }
                                if (card.zone == GameZone.BATTLEFIELD || card.isFaceDown) {
                                    InspectorChipButton(
                                        label = if (card.isFaceDown) "Turn Face-Up" else "Turn Face-Down",
                                        accent = ArenaOnSurfaceVariantDark,
                                        onClick = { onTransformOrFlip(true) }
                                    )
                                }
                            }

                            if (card.zone == GameZone.BATTLEFIELD) {
                                InspectorSectionLabel("COUNTERS & TEMP P/T (EOT)")

                                // 1. Permanent P/T Counters
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = ArenaSurfaceLowDark,
                                    border = BorderStroke(1.dp, ArenaOutlineVariantDark),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 6.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Permanent P/T Counters",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = ArenaEmerald
                                            )
                                            val permP = card.permanentPowerCounters
                                            val permT = card.permanentToughnessCounters
                                            val permPSign = if (permP >= 0) "+$permP" else "$permP"
                                            val permTSign = if (permT >= 0) "+$permT" else "$permT"
                                            ArenaStatusPill(
                                                text = "Perm: $permPSign/$permTSign",
                                                color = when {
                                                    permP > 0 || permT > 0 -> ArenaEmerald
                                                    permP < 0 || permT < 0 -> ArenaCrimson
                                                    else -> ArenaOnSurfaceVariantDark
                                                }
                                            )
                                        }
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                InspectorChipButton("+1/+1 Ctr", ArenaEmerald, modifier = Modifier.weight(1f)) {
                                                    onModifyCounter("+1/+1", 1)
                                                }
                                                InspectorChipButton("+1/+0 Ctr", ArenaGold, modifier = Modifier.weight(1f)) {
                                                    onModifyCounter("+1/+0", 1)
                                                }
                                                InspectorChipButton("+0/+1 Ctr", ArenaCyan, modifier = Modifier.weight(1f)) {
                                                    onModifyCounter("+0/+1", 1)
                                                }
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                InspectorChipButton("−1/−1 Ctr", ArenaCrimson, modifier = Modifier.weight(1f)) {
                                                    onModifyCounter("-1/-1", 1)
                                                }
                                                InspectorChipButton("−1/+0 Ctr", ArenaCrimson, modifier = Modifier.weight(1f)) {
                                                    onModifyCounter("-1/+0", 1)
                                                }
                                                InspectorChipButton("+0/−1 Ctr", ArenaCrimson, modifier = Modifier.weight(1f)) {
                                                    onModifyCounter("+0/-1", 1)
                                                }
                                            }
                                        }
                                    }
                                }

                                // 2. Temporary EOT P/T (Pump)
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = ArenaSurfaceLowDark,
                                    border = BorderStroke(1.dp, ArenaOutlineVariantDark),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 6.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        val pSign = if (card.powerMod >= 0) "+${card.powerMod}" else "${card.powerMod}"
                                        val tSign = if (card.toughnessMod >= 0) "+${card.toughnessMod}" else "${card.toughnessMod}"
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Temp EOT Pump (Until End of Turn)",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = ArenaGold
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                ArenaStatusPill(
                                                    text = "EOT: $pSign/$tSign",
                                                    color = when {
                                                        card.powerMod > 0 || card.toughnessMod > 0 -> ArenaGold
                                                        card.powerMod < 0 || card.toughnessMod < 0 -> ArenaCrimson
                                                        else -> ArenaOnSurfaceVariantDark
                                                    }
                                                )
                                                if (card.powerMod != 0 || card.toughnessMod != 0) {
                                                    InspectorChipButton("Reset", ArenaOnSurfaceVariantDark) {
                                                        onAdjustTempPt(0, 0, true)
                                                    }
                                                }
                                            }
                                        }
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                InspectorChipButton("+1/+1", ArenaEmerald, modifier = Modifier.weight(1f)) {
                                                    onAdjustTempPt(1, 1, false)
                                                }
                                                InspectorChipButton("+1/+0", ArenaGold, modifier = Modifier.weight(1f)) {
                                                    onAdjustTempPt(1, 0, false)
                                                }
                                                InspectorChipButton("+0/+1", ArenaCyan, modifier = Modifier.weight(1f)) {
                                                    onAdjustTempPt(0, 1, false)
                                                }
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                InspectorChipButton("−1/−1", ArenaCrimson, modifier = Modifier.weight(1f)) {
                                                    onAdjustTempPt(-1, -1, false)
                                                }
                                                InspectorChipButton("−1/+0", ArenaCrimson, modifier = Modifier.weight(1f)) {
                                                    onAdjustTempPt(-1, 0, false)
                                                }
                                                InspectorChipButton("+0/−1", ArenaCrimson, modifier = Modifier.weight(1f)) {
                                                    onAdjustTempPt(0, -1, false)
                                                }
                                            }
                                        }
                                    }
                                }

                                // 3. Other Counters & Board Label
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = ArenaSurfaceLowDark,
                                    border = BorderStroke(1.dp, ArenaOutlineVariantDark),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 6.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "Other Counters & Label",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = ArenaCyan
                                        )
                                        val presetOtherCounters = listOf(
                                            "Loyalty" to ArenaGold,
                                            "Charge" to ArenaCyan,
                                            "Stun" to ArenaCrimson,
                                            "Shield" to ArenaEmerald
                                        )
                                        val ptCounterKeys = setOf("+1/+1", "-1/-1", "+1/+0", "-1/+0", "+0/+1", "+0/-1")
                                        val presetNames = presetOtherCounters.map { it.first }.toSet()
                                        val customOtherCounters = card.counters.entries.filter { (type, value) ->
                                            value > 0 && type !in ptCounterKeys && type !in presetNames
                                        }

                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            presetOtherCounters.forEach { (name, color) ->
                                                InspectorSplitCounterPill(
                                                    label = name,
                                                    count = card.counters[name] ?: 0,
                                                    accent = color,
                                                    onDecrement = { onModifyCounter(name, -1) },
                                                    onIncrement = { onModifyCounter(name, 1) }
                                                )
                                            }
                                            customOtherCounters.forEach { (type, value) ->
                                                InspectorSplitCounterPill(
                                                    label = type,
                                                    count = value,
                                                    accent = ArenaCyan,
                                                    onDecrement = { onModifyCounter(type, -1) },
                                                    onIncrement = { onModifyCounter(type, 1) }
                                                )
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            InspectorChipButton(
                                                label = if (card.annotation.isNullOrBlank()) "Set Note / Label..." else "Note: ${card.annotation}",
                                                accent = ArenaGold,
                                                onClick = { showNoteEditor = !showNoteEditor }
                                            )
                                            OutlinedTextField(
                                                value = customCounterName,
                                                onValueChange = { customCounterName = it },
                                                placeholder = { Text("Custom ctr", fontSize = 10.sp) },
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (customCounterName.isNotBlank()) {
                                                InspectorChipButton("+1", ArenaCyan, filled = true) {
                                                    val trimmed = customCounterName.trim()
                                                    val normalized = presetOtherCounters
                                                        .firstOrNull { it.first.equals(trimmed, ignoreCase = true) }
                                                        ?.first ?: trimmed
                                                    onModifyCounter(normalized, 1)
                                                    customCounterName = ""
                                                }
                                            }
                                        }

                                        if (showNoteEditor) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                OutlinedTextField(
                                                    value = noteDraft,
                                                    onValueChange = { noteDraft = it },
                                                    placeholder = { Text("Annotation (e.g. Chosen type, Ring-bearer, Suspect)", fontSize = 10.sp) },
                                                    singleLine = true,
                                                    textStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                                    modifier = Modifier.weight(1f)
                                                )
                                                InspectorChipButton("Save", ArenaEmerald, filled = true) {
                                                    onSetAnnotation(noteDraft)
                                                    showNoteEditor = false
                                                }
                                                if (!card.annotation.isNullOrBlank()) {
                                                    InspectorChipButton("Clear", ArenaCrimson) {
                                                        noteDraft = ""
                                                        onSetAnnotation(null)
                                                        showNoteEditor = false
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            InspectorSectionLabel("MOVE TO ZONE / TUCK")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (card.zone != GameZone.GRAVEYARD) {
                                    InspectorChipButton("Graveyard", ArenaOnSurfaceVariantDark) {
                                        onMoveToZone(GameZone.GRAVEYARD, false, false, false, null)
                                    }
                                }
                                if (card.zone != GameZone.EXILE || card.isFaceDown) {
                                    InspectorChipButton("Exile", Color(0xFFC084FC)) {
                                        onMoveToZone(GameZone.EXILE, false, false, false, null)
                                    }
                                }
                                if (card.zone != GameZone.EXILE || !card.isFaceDown) {
                                    InspectorChipButton("Exile Face-Down", Color(0xFFC084FC)) {
                                        onMoveToZone(GameZone.EXILE, false, false, true, null)
                                    }
                                }
                                if (card.zone != GameZone.HAND) {
                                    InspectorChipButton("Hand", ArenaCyan) {
                                        onMoveToZone(GameZone.HAND, false, false, false, null)
                                    }
                                }
                                InspectorChipButton("Lib Top", ArenaGold) {
                                    onMoveToZone(GameZone.LIBRARY, false, false, false, 0)
                                }
                                InspectorChipButton("Lib Bottom", ArenaGold) {
                                    onMoveToZone(GameZone.LIBRARY, false, true, false, null)
                                }
                                InspectorChipButton("Lib 2nd", ArenaOnSurfaceVariantDark) {
                                    onMoveToZone(GameZone.LIBRARY, false, false, false, 1)
                                }
                                InspectorChipButton("Lib 3rd", ArenaOnSurfaceVariantDark) {
                                    onMoveToZone(GameZone.LIBRARY, false, false, false, 2)
                                }
                                if (card.zone != GameZone.COMMAND) {
                                    InspectorChipButton("Command", ArenaGold) {
                                        onMoveToZone(GameZone.COMMAND, false, false, false, null)
                                    }
                                }
                                if (card.zone != GameZone.SIDEBOARD) {
                                    InspectorChipButton("Sideboard", ArenaEmerald) {
                                        onMoveToZone(GameZone.SIDEBOARD, false, false, false, null)
                                    }
                                }
                            }

                            val otherSeats = players.filter { it.playerId != card.controllerId }
                            if (card.zone == GameZone.BATTLEFIELD && otherSeats.isNotEmpty()) {
                                InspectorSectionLabel("CHANGE CONTROLLER (STEAL / DONATE)")
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    otherSeats.forEach { seat ->
                                        InspectorChipButton(
                                            label = "Give to ${seat.name}",
                                            accent = ArenaCyan,
                                            onClick = { onGiveControlTo(seat.playerId) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InspectorSplitCounterPill(
    label: String,
    count: Int,
    accent: Color,
    modifier: Modifier = Modifier,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    val view = LocalView.current
    val minusFlash = remember { Animatable(0f) }
    val plusFlash = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()

    val isActive = count > 0
    val canDecrement = count > 0
    val anyFlash = maxOf(minusFlash.value, plusFlash.value)

    val leftBg = ArenaCrimson.copy(
        alpha = ((if (canDecrement) 0.16f else 0.05f) + 0.34f * minusFlash.value).coerceIn(0f, 1f)
    )
    val rightBg = accent.copy(
        alpha = ((if (isActive) 0.26f else 0.14f) + 0.34f * plusFlash.value).coerceIn(0f, 1f)
    )
    val borderColor = if (anyFlash > 0.2f) {
        Color.White.copy(alpha = (0.55f + 0.4f * anyFlash).coerceIn(0f, 1f))
    } else {
        accent.copy(alpha = if (isActive) 0.85f else 0.45f)
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = ArenaSurfaceContainerDark,
        border = BorderStroke(
            width = if (isActive || anyFlash > 0.1f) 1.25.dp else 1.dp,
            color = borderColor
        ),
        modifier = modifier
            .graphicsLayer {
                val scale = 1f - (0.03f * anyFlash)
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(999.dp))
    ) {
        Box(contentAlignment = Alignment.Center) {
            // Half-and-half background and tap targets (left = −1, right = +1)
            Row(modifier = Modifier.matchParentSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(leftBg)
                        .clickable(enabled = canDecrement) {
                            performArenaClickHaptic(view)
                            coroutineScope.launch {
                                minusFlash.snapTo(1f)
                                minusFlash.animateTo(0f, animationSpec = tween(durationMillis = 220))
                            }
                            onDecrement()
                        }
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(rightBg)
                        .clickable {
                            performArenaClickHaptic(view)
                            coroutineScope.launch {
                                plusFlash.snapTo(1f)
                                plusFlash.animateTo(0f, animationSpec = tween(durationMillis = 220))
                            }
                            onIncrement()
                        }
                )
            }

            // Foreground symbols + counter name/count
            Row(
                modifier = Modifier
                    .widthIn(min = 96.dp)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "−",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (canDecrement) ArenaCrimson else ArenaOnSurfaceVariantDark.copy(alpha = 0.4f)
                )
                Text(
                    text = if (isActive) "$label $count" else label,
                    fontSize = 10.sp,
                    fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Bold,
                    color = if (isActive) Color.White else accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                Text(
                    text = "+",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isActive) Color.White else accent
                )
            }
        }
    }
}

@Composable
internal fun InspectorSectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 9.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.8.sp,
        color = ArenaOnSurfaceVariantDark
    )
}

@Composable
internal fun InspectorChipButton(
    label: String,
    accent: Color,
    filled: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val flashAlpha = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()

    val baseBg = if (filled) accent.copy(alpha = 0.25f) else ArenaSurfaceContainerDark
    val activeBg = baseBg.copy(
        red = (baseBg.red + 0.35f * flashAlpha.value).coerceIn(0f, 1f),
        green = (baseBg.green + 0.35f * flashAlpha.value).coerceIn(0f, 1f),
        blue = (baseBg.blue + 0.35f * flashAlpha.value).coerceIn(0f, 1f),
        alpha = (baseBg.alpha + 0.45f * flashAlpha.value).coerceIn(0f, 1f)
    )
    val borderAlpha = ((if (filled) 0.8f else 0.45f) + 0.5f * flashAlpha.value).coerceIn(0f, 1f)

    Surface(
        onClick = {
            performArenaClickHaptic(view)
            coroutineScope.launch {
                flashAlpha.snapTo(1f)
                flashAlpha.animateTo(0f, animationSpec = tween(durationMillis = 220))
            }
            onClick()
        },
        modifier = modifier.graphicsLayer {
            val scale = 1f - (0.04f * flashAlpha.value)
            scaleX = scale
            scaleY = scale
        },
        shape = RoundedCornerShape(8.dp),
        color = activeBg,
        border = BorderStroke(
            width = if (flashAlpha.value > 0.1f) 1.5.dp else 1.dp,
            color = if (flashAlpha.value > 0.2f) Color.White.copy(alpha = borderAlpha) else accent.copy(alpha = borderAlpha)
        )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (filled || flashAlpha.value > 0.2f) Color.White else accent,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
    }
}
