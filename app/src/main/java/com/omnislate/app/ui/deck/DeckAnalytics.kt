package com.omnislate.app.ui.deck

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.omnislate.app.domain.deck.DeckEditorEntry
import com.omnislate.app.domain.deck.DeckZone
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.ArenaSectionCard
import com.omnislate.app.ui.ArenaStatusPill
import com.omnislate.app.ui.ManaSymbolPip
import com.omnislate.app.ui.parseManaSymbols
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DeckStatsAndAnalyticsCard(
    entries: List<DeckEditorEntry>,
    curveCounts: List<Int>
) {
    var analyticsExpanded by rememberSaveable { mutableStateOf(false) }

    val stats = remember(entries) {
        val activeEntries = entries.filter { it.zone != DeckZone.SIDEBOARD }
        val totalActiveCards = activeEntries.sumOf { it.quantity }
        val uniqueCardsCount = activeEntries.size

        var landCount = 0
        var nonLandCount = 0
        var totalNonLandCmc = 0.0
        var creatureCount = 0
        var totalCreaturePower = 0.0
        var totalCreatureToughness = 0.0
        var numericCreatureQty = 0
        var tokenCreatorCount = 0
        var rampOrDrawCount = 0
        var interactionCount = 0

        val pipCounts = linkedMapOf(
            "W" to 0,
            "U" to 0,
            "B" to 0,
            "R" to 0,
            "G" to 0,
            "C" to 0
        )

        val typeCounts = linkedMapOf(
            "Creatures" to 0,
            "Instants & Sorceries" to 0,
            "Artifacts" to 0,
            "Enchantments" to 0,
            "Planeswalkers" to 0,
            "Lands" to 0
        )

        activeEntries.forEach { entry ->
            val qty = entry.quantity
            val card = entry.card
            val typeLine = card?.typeLine.orEmpty()
            val oracle = card?.oracleText.orEmpty()
            val isLand = typeLine.contains("Land", ignoreCase = true)

            if (isLand) {
                landCount += qty
                typeCounts["Lands"] = (typeCounts["Lands"] ?: 0) + qty
            } else {
                nonLandCount += qty
                totalNonLandCmc += (card?.cmc ?: 0.0) * qty
                when {
                    typeLine.contains("Creature", ignoreCase = true) -> {
                        creatureCount += qty
                        typeCounts["Creatures"] = (typeCounts["Creatures"] ?: 0) + qty
                        val p = card?.power?.toDoubleOrNull()
                        val t = card?.toughness?.toDoubleOrNull()
                        if (p != null && t != null) {
                            totalCreaturePower += p * qty
                            totalCreatureToughness += t * qty
                            numericCreatureQty += qty
                        }
                    }
                    typeLine.contains("Instant", ignoreCase = true) ||
                        typeLine.contains("Sorcery", ignoreCase = true) -> {
                        typeCounts["Instants & Sorceries"] =
                            (typeCounts["Instants & Sorceries"] ?: 0) + qty
                    }
                    typeLine.contains("Planeswalker", ignoreCase = true) -> {
                        typeCounts["Planeswalkers"] = (typeCounts["Planeswalkers"] ?: 0) + qty
                    }
                    typeLine.contains("Artifact", ignoreCase = true) -> {
                        typeCounts["Artifacts"] = (typeCounts["Artifacts"] ?: 0) + qty
                    }
                    typeLine.contains("Enchantment", ignoreCase = true) -> {
                        typeCounts["Enchantments"] = (typeCounts["Enchantments"] ?: 0) + qty
                    }
                }
            }

            if (!card?.allPartsJson.isNullOrBlank() ||
                oracle.contains("create ", ignoreCase = true) && oracle.contains("token", ignoreCase = true)
            ) {
                tokenCreatorCount += qty
            }
            if (oracle.contains("draw a card", ignoreCase = true) ||
                oracle.contains("draw two", ignoreCase = true) ||
                oracle.contains("search your library for a", ignoreCase = true) ||
                (!isLand && oracle.contains("Add {", ignoreCase = false))
            ) {
                rampOrDrawCount += qty
            }
            if (oracle.contains("destroy target", ignoreCase = true) ||
                oracle.contains("exile target", ignoreCase = true) ||
                oracle.contains("counter target", ignoreCase = true) ||
                oracle.contains("deals ", ignoreCase = true) && oracle.contains(" damage to any target", ignoreCase = true)
            ) {
                interactionCount += qty
            }

            parseManaSymbols(card?.manaCost).forEach { sym ->
                sym.split("/").forEach { part ->
                    if (part in pipCounts) {
                        pipCounts[part] = (pipCounts[part] ?: 0) + qty
                    }
                }
            }
        }

        val avgCmc = if (nonLandCount > 0) totalNonLandCmc / nonLandCount else 0.0
        val landPct = if (totalActiveCards > 0) (landCount * 100f / totalActiveCards) else 0f
        val spellPct = if (totalActiveCards > 0) (nonLandCount * 100f / totalActiveCards) else 0f
        val avgPower = if (numericCreatureQty > 0) totalCreaturePower / numericCreatureQty else null
        val avgTough = if (numericCreatureQty > 0) totalCreatureToughness / numericCreatureQty else null

        DeckAnalyticsSnapshot(
            totalActiveCards = totalActiveCards,
            uniqueCards = uniqueCardsCount,
            landCount = landCount,
            nonLandCount = nonLandCount,
            landPct = landPct,
            spellPct = spellPct,
            avgCmc = avgCmc,
            totalCmc = totalNonLandCmc.toInt(),
            creatureCount = creatureCount,
            avgPower = avgPower,
            avgToughness = avgTough,
            tokenCreatorCount = tokenCreatorCount,
            rampOrDrawCount = rampOrDrawCount,
            interactionCount = interactionCount,
            pipCounts = pipCounts,
            typeCounts = typeCounts
        )
    }

    val maxBucket = (curveCounts.maxOrNull() ?: 1).coerceAtLeast(1)
    val totalColoredPips = stats.pipCounts.values.sum().coerceAtLeast(1)

    ArenaSectionCard(
        contentPadding = PaddingValues(
            horizontal = 14.dp,
            vertical = if (analyticsExpanded) 12.dp else 7.dp
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { analyticsExpanded = !analyticsExpanded }
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (analyticsExpanded) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Deck Stats & Analytics",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${stats.totalActiveCards} cards (${stats.uniqueCards} unique) • Avg MV ${
                                String.format(Locale.US, "%.2f", stats.avgCmc)
                            }",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Deck Stats",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${stats.totalActiveCards} cards • MV ${
                                String.format(Locale.US, "%.2f", stats.avgCmc)
                            }",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = if (analyticsExpanded) ArenaIcons.ChevronUp else ArenaIcons.ChevronDown,
                    contentDescription = if (analyticsExpanded) "Collapse deck stats" else "Expand deck stats",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }

            AnimatedVisibility(visible = analyticsExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                // Key Metric Tiles Grid (2x2)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DeckMetricTile(
                        label = "Avg Mana Value",
                        value = String.format(Locale.US, "%.2f", stats.avgCmc),
                        subvalue = "Total MV: ${stats.totalCmc}",
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    DeckMetricTile(
                        label = "Lands vs Spells",
                        value = "${stats.landCount} / ${stats.nonLandCount}",
                        subvalue = "${String.format(Locale.US, "%.0f%%", stats.landPct)} Lands • ${
                            String.format(Locale.US, "%.0f%%", stats.spellPct)
                        } Spells",
                        accentColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val creatureAvgLabel = if (stats.avgPower != null && stats.avgToughness != null) {
                        "Avg P/T ${String.format(Locale.US, "%.1f/%.1f", stats.avgPower, stats.avgToughness)}"
                    } else {
                        "Combat Bodies"
                    }
                    DeckMetricTile(
                        label = "Creatures",
                        value = "${stats.creatureCount}",
                        subvalue = creatureAvgLabel,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                    DeckMetricTile(
                        label = "Packages",
                        value = "${stats.rampOrDrawCount} Ramp/Draw",
                        subvalue = "${stats.interactionCount} Removal • ${stats.tokenCreatorCount} Token",
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Non-Land Mana Curve Bar Chart
                if (curveCounts.any { it > 0 }) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Non-Land Mana Curve",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        ArenaStatusPill(
                            text = "Avg ${String.format(Locale.US, "%.2f", stats.avgCmc)}",
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(74.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        curveCounts.forEachIndexed { idx, count ->
                            val fraction = (count.toFloat() / maxBucket.toFloat()).coerceIn(0.06f, 1f)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                Text(
                                    text = if (count > 0) count.toString() else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = false)
                                        .height((38.dp * fraction))
                                        .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                        .background(
                                            if (count > 0) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surfaceContainerHighest
                                        )
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = if (idx == 7) "7+" else idx.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Mana Pip / Devotion Distribution
                if (stats.pipCounts.values.any { it > 0 }) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "Mana Pip Devotion (${stats.pipCounts.values.sum()} Pips)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        stats.pipCounts.forEach { (sym, count) ->
                            if (count > 0) {
                                val pct = (count * 100f / totalColoredPips).toInt()
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        ManaSymbolPip(symbol = sym, size = 18.dp)
                                        Text(
                                            text = "$count ($pct%)",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Card Type Breakdown Bars
                val nonZeroTypes = stats.typeCounts.filterValues { it > 0 }
                if (nonZeroTypes.isNotEmpty() && stats.totalActiveCards > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "Card Type Breakdown",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        nonZeroTypes.forEach { (typeLabel, count) ->
                            val pct = (count.toFloat() / stats.totalActiveCards.toFloat()).coerceIn(0f, 1f)
                            val pctInt = (pct * 100f).toInt()
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = typeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "$count ($pctInt%)",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { pct },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = if (typeLabel == "Lands") {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.secondary
                                    },
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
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

private data class DeckAnalyticsSnapshot(
    val totalActiveCards: Int,
    val uniqueCards: Int,
    val landCount: Int,
    val nonLandCount: Int,
    val landPct: Float,
    val spellPct: Float,
    val avgCmc: Double,
    val totalCmc: Int,
    val creatureCount: Int,
    val avgPower: Double?,
    val avgToughness: Double?,
    val tokenCreatorCount: Int,
    val rampOrDrawCount: Int,
    val interactionCount: Int,
    val pipCounts: Map<String, Int>,
    val typeCounts: Map<String, Int>
)

@Composable
private fun DeckMetricTile(
    label: String,
    value: String,
    subvalue: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subvalue,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
