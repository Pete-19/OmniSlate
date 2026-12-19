package com.omnislate.app.ui.practice

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.ui.TabletopScreen
import com.omnislate.app.ui.theme.ArenaGoldBright
import com.omnislate.app.ui.theme.TabletopThemeId
import kotlin.math.roundToInt

private fun roundSaver(cards: PracticeCards, topic: PracticeTopic) = Saver<PracticeRound, List<String>>(
    save = { it.moves.map(PracticeMove::name) },
    restore = { PracticeRound.restore(cards, topic, it.map(PracticeMove::valueOf)) }
)

@Composable
internal fun GuidedPracticeScreen(
    cards: PracticeCards,
    tabletopThemeId: TabletopThemeId,
    keepScreenOn: Boolean,
    onCompleted: () -> Unit,
    onExit: () -> Unit
) {
    var selected by rememberSaveable { mutableStateOf<PracticeTopic?>(null) }
    val topic = selected
    if (topic == null) {
        PracticeTopics(onSelect = { selected = it }, onExit = onExit)
        BackHandler(onBack = onExit)
        return
    }

    var round by rememberSaveable(stateSaver = roundSaver(cards, topic)) { mutableStateOf(PracticeRound(cards, topic)) }
    val targets = remember { PracticeTargets() }
    val step = round.step
    val aiming = step == PracticeStep.AIM
    val choices = step?.choices.orEmpty()

    fun update(next: PracticeRound) {
        if (next === round) {
            targets.showAlternative = true
            return
        }
        round = next
        targets.showAlternative = false
        if (next.step == null) onCompleted()
    }

    SideEffect {
        targets.handCollapsed = round.handCollapsed
        targets.onExpandHand = { update(round.perform(PracticeMove.OPEN_HAND)) }
        // Start a targeting drag on the creature and allow release over the other seat.
        targets.active = if (aiming) setOf(PracticeMove.GRIFFIN_TAP) else choices.toSet()
    }

    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalPracticeTargets provides targets) {
            TabletopScreen(
                matchState = round.board,
                localPlayerId = PracticeRound.PLAYER,
                canUndo = step == PracticeStep.UNDO,
                onUndo = { update(round.perform(PracticeMove.UNDO)) },
                onDispatchAction = { update(round.dispatch(it)) },
                onSpawnLinkedToken = {},
                onExitToHome = onExit,
                keepScreenOn = keepScreenOn,
                tabletopThemeId = tabletopThemeId,
                modifier = Modifier.onlyPracticeTarget(targets).clearAndSetSemantics {}
            )
        }

        val controls = if (aiming) listOf(PracticeMove.GRIFFIN_TAP, PracticeMove.AIM) else choices
        val frames = controls.mapNotNull { control ->
            targets.bounds[control]?.takeUnless { it.isEmpty }?.let { control to it }
        }
        PracticeSpotlight(step, frames.map { it.second }, showPath = aiming)
        for ((control, bounds) in frames) {
            val label = if (aiming && control == PracticeMove.GRIFFIN_TAP) "Aim Wild Griffin" else control.label
            PracticeActivation(bounds, label) {
                update(round.perform(if (aiming) PracticeMove.AIM else control))
            }
        }

        val visibleCard = round.board.stackCards().lastOrNull() ?: round.board.cards.firstOrNull {
            it.ownerId == PracticeRound.PLAYER && it.zone != GameZone.LIBRARY
        }
        PracticePrompt(
            round = round,
            showAlternative = targets.showAlternative || frames.size != controls.size,
            onAction = { update(round.perform(it)) },
            onRead = visibleCard?.let { card -> { targets.inspectedCard = card } },
            onTopics = { selected = null },
            onReplay = { update(PracticeRound(cards, topic)) },
            onExit = onExit
        )
        PracticeCardReader(targets, round.board)
        BackHandler(onBack = onExit)
    }
}

@Composable
private fun PracticeSpotlight(step: PracticeStep?, targets: List<Rect>, showPath: Boolean = false) {
    val pulse = remember(step) { Animatable(0f) }
    LaunchedEffect(step) { pulse.animateTo(1f, tween(650)) }
    Canvas(Modifier.fillMaxSize()) {
        val radius = CornerRadius(11.dp.toPx())
        val window = Path()
        val frames = targets.map { it.inflate(3.dp.toPx()) }
        frames.forEach { window.addRoundRect(RoundRect(it, radius)) }
        clipPath(window, clipOp = ClipOp.Difference) {
            drawRect(Color(0xA3070D19))
            if (showPath && frames.size == 2) {
                drawLine(
                    ArenaGoldBright, frames.first().center, frames.last().center, strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 4.dp.toPx()))
                )
            }
        }
        drawPath(window, ArenaGoldBright, style = Stroke(2.dp.toPx()))
        frames.forEach { frame ->
            val glow = frame.inflate((5 + 12 * pulse.value).dp.toPx())
            drawRoundRect(
                ArenaGoldBright.copy(alpha = 0.7f * (1 - pulse.value)),
                topLeft = glow.topLeft, size = glow.size, cornerRadius = radius,
                style = Stroke(2.dp.toPx())
            )
        }
    }
}

// Touch goes through to the real widget. Accessibility activation has a one-tap equivalent.
@Composable
private fun PracticeActivation(target: Rect, label: String, onActivate: () -> Unit) {
    val density = LocalDensity.current
    Box(
        Modifier
            .offset { IntOffset(target.left.roundToInt(), target.top.roundToInt()) }
            .size(with(density) { target.width.toDp() }, with(density) { target.height.toDp() })
            .semantics {
                contentDescription = label
                role = Role.Button
                onClick { onActivate(); true }
            }
    )
}
