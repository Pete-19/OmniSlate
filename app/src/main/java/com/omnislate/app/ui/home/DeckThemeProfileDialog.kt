package com.omnislate.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.omnislate.app.data.persistence.SavedDeck
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.theme.ArenaCardBackView
import com.omnislate.app.ui.theme.CardSleeveId
import com.omnislate.app.ui.theme.CollapsibleThemeSubsection
import com.omnislate.app.ui.theme.PlaymatPattern
import com.omnislate.app.ui.theme.SavedCustomThemeSlot
import com.omnislate.app.ui.theme.SleeveCategory
import com.omnislate.app.ui.theme.TabletopThemeId

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DeckThemeProfileDialog(
    deck: SavedDeck,
    savedCustomThemes: List<SavedCustomThemeSlot>,
    onSaveProfile: (
        tabletopThemeId: String?,
        playmatPattern: String?,
        cardSleeveId: String?,
        customThemeSlotId: String?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTabletopThemeId by remember(deck.deckId) {
        mutableStateOf(deck.preferredTabletopThemeId)
    }
    var selectedPlaymatPattern by remember(deck.deckId) {
        mutableStateOf(deck.preferredPlaymatPattern)
    }
    var selectedCardSleeveId by remember(deck.deckId) {
        mutableStateOf(deck.preferredCardSleeveId)
    }
    var selectedCustomSlotId by remember(deck.deckId) {
        mutableStateOf(deck.preferredCustomThemeSlotId)
    }

    var playmatSectionExpanded by remember { mutableStateOf(false) }
    var customSlotSectionExpanded by remember { mutableStateOf(false) }
    var textureSectionExpanded by remember { mutableStateOf(false) }
    var sleeveSectionExpanded by remember { mutableStateOf(false) }
    var sleeveCategoryFilter by remember { mutableStateOf<SleeveCategory?>(null) }

    val hasAnyOverride = selectedTabletopThemeId != null ||
        selectedPlaymatPattern != null ||
        selectedCardSleeveId != null ||
        selectedCustomSlotId != null

    val playmatSummary = selectedTabletopThemeId
        ?.let { TabletopThemeId.fromStoredName(it).displayName }
        ?: "Global Default"
    val customSlotSummary = selectedCustomSlotId
        ?.let { id -> savedCustomThemes.firstOrNull { it.id == id }?.name }
        ?: "None (Global)"
    val textureSummary = PlaymatPattern.fromNullableStoredName(selectedPlaymatPattern)?.displayName
        ?: "Global Default"
    val resolvedSleeveOverride = CardSleeveId.fromNullableStoredName(selectedCardSleeveId)
    val sleeveSummary = resolvedSleeveOverride?.displayName ?: "Global Default"

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 680.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Deck Theme & Sleeve Profile",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${deck.name} • Automatically applied when this deck is equipped",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = ArenaIcons.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. Playmat Theme Override (Collapsible)
                    CollapsibleThemeSubsection(
                        title = "Playmat Theme",
                        summary = playmatSummary,
                        expanded = playmatSectionExpanded,
                        onToggle = { playmatSectionExpanded = !playmatSectionExpanded },
                        accentColor = MaterialTheme.colorScheme.primary
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedTabletopThemeId == null && selectedCustomSlotId == null,
                                onClick = {
                                    selectedTabletopThemeId = null
                                    selectedCustomSlotId = null
                                },
                                label = { Text("Global Default", style = MaterialTheme.typography.labelSmall) }
                            )
                            TabletopThemeId.entries.forEach { theme ->
                                val isSelected = selectedTabletopThemeId == theme.name
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectedTabletopThemeId = theme.name
                                        if (theme != TabletopThemeId.CUSTOM_COLOR && theme != TabletopThemeId.COMMANDER_ART) {
                                            selectedCustomSlotId = null
                                        }
                                    },
                                    label = { Text(theme.displayName, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }

                    // 2. Saved Custom Theme Slot (Collapsible, if any saved slots exist)
                    if (savedCustomThemes.isNotEmpty()) {
                        CollapsibleThemeSubsection(
                            title = "Saved Custom Color Slot",
                            summary = customSlotSummary,
                            expanded = customSlotSectionExpanded,
                            onToggle = { customSlotSectionExpanded = !customSlotSectionExpanded },
                            accentColor = MaterialTheme.colorScheme.secondary
                        ) {
                            Text(
                                text = "Bind one of your saved custom palettes directly to this deck.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item(key = "slot_global") {
                                    FilterChip(
                                        selected = selectedCustomSlotId == null,
                                        onClick = { selectedCustomSlotId = null },
                                        label = { Text("None (Global)", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                items(savedCustomThemes, key = { it.id }) { slot ->
                                    val isSelected = selectedCustomSlotId == slot.id
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            selectedCustomSlotId = slot.id
                                            if (selectedTabletopThemeId == null) {
                                                selectedTabletopThemeId = TabletopThemeId.CUSTOM_COLOR.name
                                            }
                                        },
                                        leadingIcon = {
                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(slot.config.tabletopAccentHex))
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(slot.config.tabletopBgHex))
                                                )
                                            }
                                        },
                                        label = { Text(slot.name, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                    }

                    // 3. Independent Playmat Surface Texture Override (Collapsible)
                    CollapsibleThemeSubsection(
                        title = "Playmat Surface Texture",
                        summary = textureSummary,
                        expanded = textureSectionExpanded,
                        onToggle = { textureSectionExpanded = !textureSectionExpanded },
                        accentColor = MaterialTheme.colorScheme.primary
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedPlaymatPattern == null,
                                onClick = { selectedPlaymatPattern = null },
                                label = { Text("Global Default", style = MaterialTheme.typography.labelSmall) }
                            )
                            PlaymatPattern.entries.forEach { pattern ->
                                FilterChip(
                                    selected = selectedPlaymatPattern == pattern.name,
                                    onClick = { selectedPlaymatPattern = pattern.name },
                                    label = { Text(pattern.displayName, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }

                    // 4. Card Sleeve / Card Back Override (Collapsible with category filters)
                    CollapsibleThemeSubsection(
                        title = "Card Sleeve & Back",
                        summary = sleeveSummary,
                        expanded = sleeveSectionExpanded,
                        onToggle = { sleeveSectionExpanded = !sleeveSectionExpanded },
                        accentColor = MaterialTheme.colorScheme.primary,
                        leadingPreview = if (resolvedSleeveOverride != null) {
                            {
                                ArenaCardBackView(
                                    sleeveId = resolvedSleeveOverride,
                                    cornerRadius = 3.dp,
                                    modifier = Modifier
                                        .width(18.dp)
                                        .aspectRatio(0.714f)
                                )
                            }
                        } else {
                            null
                        }
                    ) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val categoryFilters = listOf(
                                null to "All",
                                SleeveCategory.CLASSIC_AND_ART to "Classic & Art",
                                SleeveCategory.GUILD_CRESTS to "Guilds (10)",
                                SleeveCategory.SOLID_TEXTURED to "Solid Textured"
                            )
                            items(categoryFilters, key = { it.second }) { (cat, label) ->
                                FilterChip(
                                    selected = sleeveCategoryFilter == cat,
                                    onClick = { sleeveCategoryFilter = cat },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        val filteredSleeves = remember(sleeveCategoryFilter) {
                            if (sleeveCategoryFilter == null) {
                                CardSleeveId.entries
                            } else {
                                CardSleeveId.entries.filter { it.category == sleeveCategoryFilter }
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item(key = "sleeve_global") {
                                val isGlobal = selectedCardSleeveId == null
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isGlobal) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    border = BorderStroke(
                                        width = if (isGlobal) 1.5.dp else 1.dp,
                                        color = if (isGlobal) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    ),
                                    modifier = Modifier
                                        .width(74.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { selectedCardSleeveId = null }
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(42.dp)
                                                .aspectRatio(0.714f)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = ArenaIcons.Sparkles,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Text(
                                            text = "Global",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            items(filteredSleeves, key = { it.name }) { sleeve ->
                                val isSelected = selectedCardSleeveId == sleeve.name
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    ),
                                    modifier = Modifier
                                        .width(74.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { selectedCardSleeveId = sleeve.name }
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        ArenaCardBackView(
                                            sleeveId = sleeve,
                                            modifier = Modifier
                                                .width(42.dp)
                                                .aspectRatio(0.714f),
                                            cornerRadius = 6.dp
                                        )
                                        Text(
                                            text = sleeve.displayName,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Footer Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        enabled = hasAnyOverride,
                        onClick = {
                            selectedTabletopThemeId = null
                            selectedPlaymatPattern = null
                            selectedCardSleeveId = null
                            selectedCustomSlotId = null
                        }
                    ) {
                        Text("Reset to Global")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onDismiss) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                onSaveProfile(
                                    selectedTabletopThemeId,
                                    selectedPlaymatPattern,
                                    selectedCardSleeveId,
                                    selectedCustomSlotId
                                )
                            }
                        ) {
                            Text("Save Profile", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
