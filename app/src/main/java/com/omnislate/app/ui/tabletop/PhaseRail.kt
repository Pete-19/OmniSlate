package com.omnislate.app.ui.tabletop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnislate.app.game.model.TurnPhase
import com.omnislate.app.game.model.formatMatchTimer
import com.omnislate.app.ui.practice.practiceTarget
import com.omnislate.app.ui.practice.PracticeMove
import com.omnislate.app.ui.theme.ArenaCrimson
import com.omnislate.app.ui.theme.ArenaCrimsonContainer
import com.omnislate.app.ui.theme.ArenaCyan
import com.omnislate.app.ui.theme.ArenaCyanContainer
import com.omnislate.app.ui.theme.ArenaGold
import com.omnislate.app.ui.theme.ArenaGoldContainer
import com.omnislate.app.ui.theme.ArenaOnSurfaceVariantDark
import com.omnislate.app.ui.theme.ArenaOutlineDark
import com.omnislate.app.ui.theme.ArenaOutlineVariantDark
import com.omnislate.app.ui.theme.ArenaSurfaceContainerDark
import com.omnislate.app.ui.theme.LocalTabletopPalette
import com.omnislate.app.ui.verticalScrollWithIndicator

@Composable
internal fun CockatricePhaseRail(
    turnNumber: Int,
    waitingForHost: Boolean = false,
    queueFull: Boolean = false,
    readElapsedSeconds: () -> Long,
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
                        text = when {
                            queueFull -> "WAIT"
                            waitingForHost -> "SYNC…"
                            else -> formatMatchTimer(readElapsedSeconds())
                        },
                        modifier = if (waitingForHost) Modifier.semantics {
                            contentDescription = if (queueFull) "Move queue full. Waiting for host."
                                else "Syncing with host"
                        } else Modifier,
                        fontSize = 7.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = if (queueFull) ArenaCrimson else if (waitingForHost) ArenaGold else ArenaCyan,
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
                            .practiceTarget(when (phase) {
                                TurnPhase.ATTACKERS -> PracticeMove.ATTACK
                                TurnPhase.DAMAGE -> PracticeMove.DAMAGE
                                else -> null
                            })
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
                    .practiceTarget(PracticeMove.PASS)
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
