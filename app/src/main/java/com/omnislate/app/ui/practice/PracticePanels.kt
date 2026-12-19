package com.omnislate.app.ui.practice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.theme.ArenaCyan
import com.omnislate.app.ui.theme.ArenaEmerald
import com.omnislate.app.ui.theme.ArenaGoldBright
import com.omnislate.app.ui.theme.ArenaSurfaceDark

private val secondaryText = Color(0xFFD6E2F5)

@Composable
internal fun PracticeTopics(onSelect: (PracticeTopic) -> Unit, onExit: () -> Unit) {
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF14243C), Color(0xFF080F1C))))
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        val columns = if (maxWidth >= 560.dp) 2 else 1
        Column(
            Modifier.widthIn(max = 780.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Practice controls", color = Color.White, fontWeight = FontWeight.Bold,
                        fontSize = 24.sp, lineHeight = 29.sp, modifier = Modifier.semantics { heading() }
                    )
                    Text("Pick any topic. Your match and decks stay unchanged.", color = secondaryText, fontSize = 13.sp)
                }
                ExitPractice(onExit)
            }
            for (row in PracticeTopic.entries.chunked(columns)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (topic in row) {
                        val (icon, tint) = when (topic) {
                            PracticeTopic.CARDS -> ArenaIcons.Cards to ArenaGoldBright
                            PracticeTopic.TARGETS -> ArenaIcons.Target to ArenaCyan
                            PracticeTopic.STACK -> ArenaIcons.Layers to ArenaEmerald
                            PracticeTopic.LIFE -> ArenaIcons.Heart to Color(0xFFFF9F99)
                        }
                        Surface(
                            onClick = { onSelect(topic) },
                            modifier = Modifier.weight(1f),
                            color = ArenaSurfaceDark,
                            border = BorderStroke(1.dp, tint.copy(alpha = .42f)),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Row(
                                Modifier.heightIn(min = 92.dp).padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    icon, null, tint = tint,
                                    modifier = Modifier.size(40.dp).background(tint.copy(.12f), RoundedCornerShape(12.dp)).padding(9.dp)
                                )
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(topic.title, color = Color.White, fontSize = 17.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
                                    Text(topic.summary, color = secondaryText, fontSize = 13.sp, lineHeight = 17.sp)
                                }
                                Icon(ArenaIcons.Play, null, tint = tint, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExitPractice(onExit: () -> Unit) {
    IconButton(onClick = onExit, modifier = Modifier.size(40.dp)) {
        Icon(ArenaIcons.Close, "Exit practice", tint = secondaryText, modifier = Modifier.size(17.dp))
    }
}

@Composable
internal fun PracticePrompt(
    round: PracticeRound,
    showAlternative: Boolean,
    onAction: (PracticeMove) -> Unit,
    onRead: (() -> Unit)?,
    onTopics: () -> Unit,
    onReplay: () -> Unit,
    onExit: () -> Unit
) {
    val step = round.step
    val otherSeat = step == PracticeStep.AIM || step == PracticeStep.SEAT
    val stackAction = step == PracticeStep.RESOLVE || step == PracticeStep.RESOLVE_SHOCK || step == PracticeStep.COUNTER_SHOCK
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        // Keep the hand, the phase rail and the current control clear of the prompt.
        val below = (stackAction && maxWidth < 620.dp) || (step == PracticeStep.UNDO && maxWidth < 500.dp)
        val start = when {
            otherSeat -> maxWidth * .48f
            below || step == null -> 8.dp
            else -> 54.dp
        }
        val end = when {
            below || otherSeat || step == null -> 8.dp
            stackAction || (maxWidth >= 760.dp && round.board.stackCards().isNotEmpty()) -> 390.dp
            else -> 158.dp
        }
        val limit = when {
            step == null || stackAction && !below -> maxHeight
            step == PracticeStep.CLEAR -> maxHeight * .43f
            else -> maxHeight * .54f
        }
        val accent = if (step == null) ArenaEmerald else ArenaGoldBright
        Box(
            Modifier.fillMaxSize().padding(start = start, end = end, top = 6.dp, bottom = 6.dp),
            contentAlignment = if (below) Alignment.BottomCenter else Alignment.TopCenter
        ) {
            Surface(
                shape = RoundedCornerShape(15.dp),
                color = ArenaSurfaceDark.copy(.98f),
                border = BorderStroke(1.dp, accent.copy(.65f)),
                modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().heightIn(max = limit)
            ) {
                val scroll = key(step) { rememberScrollState() }
                Column(Modifier.verticalScroll(scroll).padding(horizontal = 12.dp).padding(bottom = 10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onTopics, contentPadding = PaddingValues(2.dp)) {
                            Icon(ArenaIcons.SpreadGrid, null, tint = ArenaCyan, modifier = Modifier.size(14.dp))
                            Text("Topics", color = ArenaCyan, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp))
                        }
                        Text(
                            if (step == null) round.topic.title else "${round.moves.size + 1} / ${round.topic.steps.size}",
                            color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f).padding(start = 10.dp)
                        )
                        if (onRead != null && step != null) {
                            IconButton(onClick = onRead, modifier = Modifier.size(36.dp)) {
                                Icon(ArenaIcons.Cards, "Read cards", tint = ArenaCyan, modifier = Modifier.size(18.dp))
                            }
                        }
                        ExitPractice(onExit)
                    }
                    if (step == null) {
                        Row(
                            Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Topic complete", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f).semantics { heading() }
                            )
                            TextButton(onClick = onReplay) { Text("Repeat", color = ArenaCyan) }
                            Button(
                                onClick = onExit,
                                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = ArenaSurfaceDark)
                            ) { Text("Done") }
                        }
                    } else {
                        Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                            Text(step.title, fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(step.instruction, fontSize = 13.sp, lineHeight = 17.sp, color = secondaryText)
                        }
                        if (showAlternative) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                step.choices.forEach { move ->
                                    TextButton(onClick = { onAction(move) }, contentPadding = PaddingValues(4.dp)) {
                                        Text(move.label, color = ArenaCyan, fontSize = 12.sp)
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
