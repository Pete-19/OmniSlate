package com.omnislate.app.ui.practice

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.MatchState
import com.omnislate.app.ui.tabletop.ReadCardOracleDialog

internal val LocalPracticeTargets = staticCompositionLocalOf<PracticeTargets?> { null }

internal class PracticeTargets {
    val bounds = mutableStateMapOf<PracticeMove, Rect>()
    var inspectedCard by mutableStateOf<CardInstance?>(null)
    var handCollapsed by mutableStateOf(false)
    var onExpandHand: (() -> Unit)? = null
    var active by mutableStateOf(emptySet<PracticeMove>())
    var showAlternative by mutableStateOf(false)
}

@Composable
internal fun PracticeCardReader(targets: PracticeTargets, board: MatchState) {
    val card = targets.inspectedCard ?: return
    val visible = board.cards.filter {
        it.zone != GameZone.LIBRARY && (it.zone != GameZone.HAND || it.ownerId == PracticeRound.PLAYER)
    }
    ReadCardOracleDialog(card = card, cards = visible, onDismiss = { targets.inspectedCard = null })
}

/** Attach to the real tabletop controls. Normal matches do no extra layout work. */
@Composable
internal fun Modifier.practiceTarget(step: PracticeMove?): Modifier {
    if (step == null) return this
    val targets = LocalPracticeTargets.current ?: return this
    val requester = remember { BringIntoViewRequester() }
    val containerHeightPx = LocalWindowInfo.current.containerSize.height
    val fontScale = LocalDensity.current.fontScale
    DisposableEffect(step) {
        onDispose { targets.bounds.remove(step) }
    }
    LaunchedEffect(targets.active, containerHeightPx, fontScale) {
        if (step in targets.active) {
            withFrameNanos { }
            requester.bringIntoView()
        }
    }
    return bringIntoViewRequester(requester).onGloballyPositioned { targets.bounds[step] = it.boundsInRoot() }
}

/** Decide on pointer down so a swipe can finish outside the highlighted card. */
internal fun Modifier.onlyPracticeTarget(targets: PracticeTargets): Modifier = pointerInput(targets) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (targets.active.none { targets.bounds[it]?.contains(down.position) == true }) {
            targets.showAlternative = true
            down.consume()
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
        }
    }
}
