package com.phaseshift.desktop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.phaseshift.app.game.model.GameAction

fun main() = application {
    val controller = remember { DesktopController() }
    val windowState = rememberWindowState(size = DpSize(1360.dp, 840.dp))

    DisposableEffect(Unit) {
        onDispose { controller.shutdown() }
    }

    Window(
        onCloseRequest = {
            controller.shutdown()
            exitApplication()
        },
        title = "PhaseShift Desktop — MTG Tabletop",
        state = windowState,
        onPreviewKeyEvent = { event ->
            if (event.type == KeyEventType.KeyDown && controller.activeTab.value == DesktopScreenTab.TABLETOP) {
                val seatId = controller.network.localSeatPlayerId.value
                when {
                    (event.isCtrlPressed || event.isMetaPressed) && event.key == Key.Z -> {
                        controller.undoLastAction()
                        true
                    }
                    !event.isCtrlPressed && !event.isMetaPressed && event.key == Key.D -> {
                        controller.dispatchAction(GameAction.DrawCard(seatId, 1))
                        true
                    }
                    !event.isCtrlPressed && !event.isMetaPressed && event.key == Key.U -> {
                        controller.dispatchAction(GameAction.UntapAll(seatId))
                        true
                    }
                    event.key == Key.Spacebar -> {
                        controller.dispatchAction(GameAction.AdvancePhase(passTurn = false))
                        true
                    }
                    else -> false
                }
            } else {
                false
            }
        }
    ) {
        PhaseShiftDesktopTheme {
            DesktopRootShell(controller)
        }
    }
}

@Composable
private fun DesktopRootShell(controller: DesktopController) {
    val activeTab by controller.activeTab.collectAsState()
    val profile by controller.profile.collectAsState()
    val incomingInvite by controller.network.incomingInvite.collectAsState()
    val statusBanner by controller.statusBanner.collectAsState()
    val activeMatch by controller.activeMatch.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DesktopColors.Bg)
    ) {
        // Incoming Cross-Play Invite Banner
        incomingInvite?.let { invite ->
            Surface(
                color = DesktopColors.Cyan.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, DesktopColors.Cyan),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Incoming Match Invite from ${invite.hostDisplayName} (${invite.hostFriendCode})",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { controller.network.acceptIncomingInvite(invite) },
                            colors = ButtonDefaults.buttonColors(containerColor = DesktopColors.Emerald, contentColor = Color.Black)
                        ) { Text("Accept & Join", fontWeight = FontWeight.Bold) }
                        OutlinedButton(onClick = { controller.network.dismissIncomingInvite() }) { Text("Decline") }
                    }
                }
            }
        }

        // Optional status notification bar
        statusBanner?.let { banner ->
            Surface(
                color = DesktopColors.SurfaceHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(banner, fontSize = 12.sp, color = DesktopColors.Gold)
                    TextButton(onClick = { controller.postBanner(null) }) { Text("Dismiss", fontSize = 11.sp) }
                }
            }
        }

        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            // Left Navigation Rail
            Surface(
                color = DesktopColors.Surface,
                border = BorderStroke(1.dp, DesktopColors.Outline),
                modifier = Modifier.width(176.dp).fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "PHASESHIFT",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = DesktopColors.Gold
                    )
                    Text(
                        text = "Desktop • ${profile.friendCode.ifEmpty { "......" }}",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = DesktopColors.Cyan
                    )

                    HorizontalDivider(color = DesktopColors.Outline)

                    val navItems = buildList {
                        add(DesktopScreenTab.PLAY to "Play & Saves")
                        add(DesktopScreenTab.MULTIPLAYER to "Multiplayer")
                        add(DesktopScreenTab.DECKS to "Decks")
                        if (activeMatch != null) {
                            add(DesktopScreenTab.TABLETOP to "Tabletop (Live)")
                        }
                    }

                    navItems.forEach { (tab, label) ->
                        val selected = activeTab == tab
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) DesktopColors.Gold.copy(alpha = 0.2f) else Color.Transparent,
                            border = if (selected) BorderStroke(1.dp, DesktopColors.Gold) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { controller.selectTab(tab) }
                        ) {
                            Text(
                                text = label,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (selected) DesktopColors.Gold else Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }

                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "Shared Engine v1.0\nAndroid Cross-Play Ready",
                        fontSize = 10.sp,
                        color = DesktopColors.Muted
                    )
                }
            }

            // Content Area
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                when (activeTab) {
                    DesktopScreenTab.PLAY -> DesktopPlayScreen(controller)
                    DesktopScreenTab.MULTIPLAYER -> DesktopMultiplayerScreen(controller)
                    DesktopScreenTab.DECKS -> DesktopDecksScreen(controller)
                    DesktopScreenTab.TABLETOP -> DesktopTabletopScreen(controller)
                }
            }
        }
    }
}
