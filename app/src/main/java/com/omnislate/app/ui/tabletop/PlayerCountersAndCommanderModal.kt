package com.omnislate.app.ui.tabletop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.ArenaStatusPill
import com.omnislate.app.ui.theme.ArenaCrimson
import com.omnislate.app.ui.theme.ArenaCyan
import com.omnislate.app.ui.theme.ArenaEmerald
import com.omnislate.app.ui.theme.ArenaGold
import com.omnislate.app.ui.theme.ArenaOnSurfaceVariantDark
import com.omnislate.app.ui.theme.ArenaOutlineVariantDark
import com.omnislate.app.ui.theme.ArenaSurfaceContainerDark
import com.omnislate.app.ui.theme.LocalTabletopPalette
import com.omnislate.app.ui.verticalScrollWithIndicator

internal data class CommanderDamageSourceEntry(
    val damageKey: String,
    val displayLabel: String,
    val subtitle: String,
    val accent: Color,
    val legacyKey: String? = null
)

@Composable
internal fun PlayerCountersAndCommanderModal(
    player: PlayerState,
    playerCommanders: List<String> = emptyList(),
    commanderDamageSources: List<CommanderDamageSourceEntry>,
    readOnly: Boolean = false,
    onPoisonDelta: (Int) -> Unit,
    onEnergyDelta: (Int) -> Unit,
    onExperienceDelta: (Int) -> Unit,
    onCommanderCastDelta: (commanderKey: String?, delta: Int) -> Unit,
    onStormDelta: (Int) -> Unit,
    onCommanderDamageDelta: (String, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val tabletopPalette = LocalTabletopPalette.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = tabletopPalette.hudSurface,
            border = BorderStroke(1.5.dp, tabletopPalette.accentPrimary.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 680.dp)
                .fillMaxHeight(0.90f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${player.name} — Counters & Commander Damage",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (readOnly) {
                            ArenaStatusPill(text = "Read-Only", color = ArenaGold, icon = ArenaIcons.Lock)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(ArenaIcons.Close, contentDescription = "Close", tint = ArenaOnSurfaceVariantDark)
                    }
                }

                HorizontalDivider(color = ArenaOutlineVariantDark)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScrollWithIndicator(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CounterAdjustRow(
                        label = "Poison Counters",
                        subtitle = if (player.poisonCounters >= 10) "10+ LETHAL" else "10 counters = lethal",
                        value = player.poisonCounters,
                        accent = if (player.poisonCounters >= 10) ArenaCrimson else ArenaEmerald,
                        readOnly = readOnly,
                        onDelta = onPoisonDelta
                    )

                    if (playerCommanders.size >= 2) {
                        // Separate cast tax tracker per Partner / Background commander
                        playerCommanders.forEach { cmdName ->
                            val casts = player.castCountForCommander(cmdName, isSingleCommander = false)
                            CounterAdjustRow(
                                label = "$cmdName — Cast Tax",
                                subtitle = "+${casts * 2} generic mana to recast from Command Zone",
                                value = casts,
                                accent = ArenaGold,
                                readOnly = readOnly,
                                onDelta = { delta -> onCommanderCastDelta(cmdName, delta) }
                            )
                        }
                    } else {
                        val singleCmd = playerCommanders.firstOrNull()
                        val casts = if (singleCmd != null) {
                            player.castCountForCommander(singleCmd, isSingleCommander = true)
                        } else {
                            player.commanderCastCount
                        }
                        CounterAdjustRow(
                            label = if (singleCmd != null) "Commander Cast Tax ($singleCmd)" else "Commander Cast Tax",
                            subtitle = "+${casts * 2} generic mana to recast from Command Zone",
                            value = casts,
                            accent = ArenaGold,
                            readOnly = readOnly,
                            onDelta = { delta -> onCommanderCastDelta(singleCmd, delta) }
                        )
                    }

                    CounterAdjustRow(
                        label = "Energy Counters {E}",
                        subtitle = "Spend on energy abilities",
                        value = player.energyCounters,
                        accent = ArenaCyan,
                        readOnly = readOnly,
                        onDelta = onEnergyDelta
                    )
                    CounterAdjustRow(
                        label = "Experience Counters",
                        subtitle = "Persists on player across turns",
                        value = player.experienceCounters,
                        accent = Color(0xFFC084FC),
                        readOnly = readOnly,
                        onDelta = onExperienceDelta
                    )
                    CounterAdjustRow(
                        label = "Storm Count",
                        subtitle = "Spells cast this turn (resets on turn pass)",
                        value = player.stormCount,
                        accent = ArenaCrimson,
                        readOnly = readOnly,
                        onDelta = onStormDelta
                    )

                    HorizontalDivider(color = ArenaOutlineVariantDark)

                    Text(
                        text = "COMMANDER DAMAGE RECEIVED (21 PER COMMANDER = LETHAL • ADJUSTS LIFE)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ArenaOnSurfaceVariantDark
                    )
                    commanderDamageSources.forEach { source ->
                        val currentDamage = player.commanderDamageReceived[source.damageKey]
                            ?: source.legacyKey?.let { player.commanderDamageReceived[it] }
                            ?: 0
                        CounterAdjustRow(
                            label = source.displayLabel,
                            subtitle = if (currentDamage >= 21) {
                                "${source.subtitle} • 21+ LETHAL"
                            } else {
                                source.subtitle
                            },
                            value = currentDamage,
                            accent = if (currentDamage >= 21) ArenaCrimson else source.accent,
                            readOnly = readOnly,
                            onDelta = { delta -> onCommanderDamageDelta(source.damageKey, delta) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp)
                    ) {
                        Text("Done", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun CounterAdjustRow(
    label: String,
    value: Int,
    accent: Color,
    subtitle: String? = null,
    readOnly: Boolean = false,
    onDelta: (Int) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ArenaSurfaceContainerDark,
        border = BorderStroke(1.dp, ArenaOutlineVariantDark),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = label,
                    fontSize = 13.5.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = if (subtitle.contains("LETHAL", ignoreCase = true)) {
                            ArenaCrimson
                        } else {
                            ArenaOnSurfaceVariantDark
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!readOnly) {
                    InspectorChipButton("−1", ArenaCrimson) { onDelta(-1) }
                }
                Text(
                    text = value.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    color = accent,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.widthIn(min = 24.dp),
                    textAlign = TextAlign.Center
                )
                if (!readOnly) {
                    InspectorChipButton("+1", ArenaEmerald) { onDelta(1) }
                }
            }
        }
    }
}
