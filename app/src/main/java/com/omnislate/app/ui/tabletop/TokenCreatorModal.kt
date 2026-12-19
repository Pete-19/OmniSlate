package com.omnislate.app.ui.tabletop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.omnislate.app.data.local.OracleCard
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.ArenaStatusPill
import com.omnislate.app.ui.arenaLazyVerticalScrollbar
import com.omnislate.app.ui.theme.ArenaCrimson
import com.omnislate.app.ui.theme.ArenaCyan
import com.omnislate.app.ui.theme.ArenaEmerald
import com.omnislate.app.ui.theme.ArenaGold
import com.omnislate.app.ui.theme.ArenaOnSurfaceVariantDark
import com.omnislate.app.ui.theme.ArenaOutlineDark
import com.omnislate.app.ui.theme.ArenaOutlineVariantDark
import com.omnislate.app.ui.theme.ArenaSurfaceContainerDark
import com.omnislate.app.ui.theme.ArenaSurfaceDark
import com.omnislate.app.ui.theme.ArenaSurfaceLowDark
import com.omnislate.app.ui.verticalScrollWithIndicator
import kotlinx.coroutines.delay

internal data class TokenPreset(
    val name: String,
    val typeLine: String,
    val power: String?,
    val toughness: String?,
    val oracleText: String,
    val accent: Color
)

private val COMMON_TOKEN_PRESETS = listOf(
    TokenPreset(
        name = "Treasure",
        typeLine = "Token Artifact — Treasure",
        power = null,
        toughness = null,
        oracleText = "{T}, Sacrifice this artifact: Add one mana of any color.",
        accent = ArenaGold
    ),
    TokenPreset(
        name = "Clue",
        typeLine = "Token Artifact — Clue",
        power = null,
        toughness = null,
        oracleText = "{2}, Sacrifice this artifact: Draw a card.",
        accent = ArenaCyan
    ),
    TokenPreset(
        name = "Food",
        typeLine = "Token Artifact — Food",
        power = null,
        toughness = null,
        oracleText = "{2}, {T}, Sacrifice this artifact: You gain 3 life.",
        accent = ArenaEmerald
    ),
    TokenPreset(
        name = "Blood",
        typeLine = "Token Artifact — Blood",
        power = null,
        toughness = null,
        oracleText = "{1}, {T}, Discard a card, Sacrifice this artifact: Draw a card.",
        accent = ArenaCrimson
    ),
    TokenPreset(
        name = "Map",
        typeLine = "Token Artifact — Map",
        power = null,
        toughness = null,
        oracleText = "{1}, {T}, Sacrifice this artifact: Target creature you control explores. Activate only as a sorcery.",
        accent = ArenaCyan
    ),
    TokenPreset(
        name = "Soldier",
        typeLine = "Token Creature — Soldier",
        power = "1",
        toughness = "1",
        oracleText = "",
        accent = Color(0xFFFDE68A)
    ),
    TokenPreset(
        name = "Spirit",
        typeLine = "Token Creature — Spirit",
        power = "1",
        toughness = "1",
        oracleText = "Flying",
        accent = Color(0xFFBAE6FD)
    ),
    TokenPreset(
        name = "Goblin",
        typeLine = "Token Creature — Goblin",
        power = "1",
        toughness = "1",
        oracleText = "",
        accent = ArenaCrimson
    ),
    TokenPreset(
        name = "Zombie",
        typeLine = "Token Creature — Zombie",
        power = "2",
        toughness = "2",
        oracleText = "",
        accent = Color(0xFFC084FC)
    ),
    TokenPreset(
        name = "Beast",
        typeLine = "Token Creature — Beast",
        power = "3",
        toughness = "3",
        oracleText = "",
        accent = ArenaEmerald
    ),
    TokenPreset(
        name = "Angel",
        typeLine = "Token Creature — Angel",
        power = "4",
        toughness = "4",
        oracleText = "Flying, vigilance",
        accent = ArenaGold
    ),
    TokenPreset(
        name = "Copy Token",
        typeLine = "Token Creature — Shapeshifter",
        power = "0",
        toughness = "0",
        oracleText = "Token copy of a permanent or spell.",
        accent = ArenaCyan
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TokenCreatorModal(
    players: List<PlayerState>,
    defaultControllerId: String,
    onSearchTokens: suspend (String) -> List<OracleCard> = { emptyList() },
    onSpawnOracleToken: (
        controllerId: String,
        tokenCard: OracleCard,
        count: Int,
        enterTapped: Boolean
    ) -> Unit = { _, _, _, _ -> },
    onCreateTokens: (
        controllerId: String,
        name: String,
        typeLine: String,
        power: String?,
        toughness: String?,
        oracleText: String?,
        count: Int,
        enterTapped: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedControllerId by remember { mutableStateOf(defaultControllerId) }
    var customName by remember { mutableStateOf("Spirit") }
    var customType by remember { mutableStateOf("Token Creature — Spirit") }
    var customPower by remember { mutableStateOf("1") }
    var customToughness by remember { mutableStateOf("1") }
    var customText by remember { mutableStateOf("Flying") }
    var quantity by remember { mutableIntStateOf(1) }
    var enterTapped by remember { mutableStateOf(false) }

    var showTokenSearch by remember { mutableStateOf(false) }
    var tokenSearchQuery by remember { mutableStateOf("") }
    var tokenSearchResults by remember { mutableStateOf<List<OracleCard>>(emptyList()) }
    var isSearchingTokens by remember { mutableStateOf(false) }
    var searchNonce by remember { mutableIntStateOf(0) }
    val searchListState = rememberLazyListState()

    LaunchedEffect(showTokenSearch, tokenSearchQuery, searchNonce) {
        if (!showTokenSearch) return@LaunchedEffect
        isSearchingTokens = true
        if (tokenSearchQuery.isNotBlank()) {
            delay(180L)
        }
        tokenSearchResults = runCatching { onSearchTokens(tokenSearchQuery) }.getOrDefault(emptyList())
        isSearchingTokens = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .fillMaxHeight(0.92f),
            shape = RoundedCornerShape(18.dp),
            color = ArenaSurfaceDark,
            border = BorderStroke(1.5.dp, ArenaGold.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (showTokenSearch) ArenaIcons.Search else ArenaIcons.Sparkles,
                            contentDescription = null,
                            tint = if (showTokenSearch) ArenaCyan else ArenaGold,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = if (showTokenSearch) "Search Actual Tokens" else "Create Tokens",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = if (showTokenSearch) {
                                    "Search official MTG tokens & emblems — tap any card to spawn ×$quantity"
                                } else {
                                    "Tap a preset, search official tokens, or customize below"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = ArenaOnSurfaceVariantDark
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (showTokenSearch) ArenaCyan.copy(alpha = 0.22f) else ArenaSurfaceContainerDark,
                            border = BorderStroke(
                                1.dp,
                                if (showTokenSearch) ArenaCyan else ArenaCyan.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { showTokenSearch = !showTokenSearch }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (showTokenSearch) ArenaIcons.Sparkles else ArenaIcons.Search,
                                    contentDescription = null,
                                    tint = if (showTokenSearch) ArenaGold else ArenaCyan,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (showTokenSearch) "Presets & Custom" else "Search Tokens",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (showTokenSearch) ArenaGold else ArenaCyan
                                )
                            }
                        }
                        listOf(1, 2, 3, 5).forEach { countOption ->
                            ArenaStatusPill(
                                text = "×$countOption",
                                color = if (quantity == countOption) ArenaGold else ArenaOnSurfaceVariantDark,
                                onClick = { quantity = countOption }
                            )
                        }
                        ArenaStatusPill(
                            text = if (enterTapped) "Tapped ✓" else "Untapped",
                            color = if (enterTapped) ArenaGold else ArenaOnSurfaceVariantDark,
                            onClick = { enterTapped = !enterTapped }
                        )
                        IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                            Icon(ArenaIcons.Close, contentDescription = "Close", tint = ArenaOnSurfaceVariantDark)
                        }
                    }
                }

                if (players.size > 1) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("For Seat:", fontSize = 11.sp, color = ArenaOnSurfaceVariantDark)
                        players.forEach { seat ->
                            ArenaStatusPill(
                                text = seat.name,
                                color = if (seat.playerId == selectedControllerId) ArenaCyan else ArenaOnSurfaceVariantDark,
                                onClick = { selectedControllerId = seat.playerId }
                            )
                        }
                    }
                }

                HorizontalDivider(color = ArenaOutlineVariantDark)

                if (showTokenSearch) {
                    // Real MTG Token & Emblem Search View
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = tokenSearchQuery,
                                onValueChange = { tokenSearchQuery = it },
                                placeholder = {
                                    Text(
                                        text = "Search tokens (e.g. Treasure, 4/4 Angel, Spirit, Zombie, Emblem)...",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = ArenaIcons.Search,
                                        contentDescription = null,
                                        tint = ArenaCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                trailingIcon = if (tokenSearchQuery.isNotEmpty()) {
                                    {
                                        IconButton(onClick = { tokenSearchQuery = "" }) {
                                            Icon(
                                                imageVector = ArenaIcons.Close,
                                                contentDescription = "Clear search",
                                                tint = ArenaOnSurfaceVariantDark,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                } else null,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { searchNonce++ }),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { searchNonce++ },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ArenaCyan,
                                    contentColor = Color(0xFF041420)
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(50.dp)
                            ) {
                                Icon(
                                    imageVector = ArenaIcons.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Search", fontWeight = FontWeight.ExtraBold)
                            }
                        }

                        if (isSearchingTokens && tokenSearchResults.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = ArenaCyan
                                    )
                                    Text(
                                        text = "Searching official tokens...",
                                        color = ArenaOnSurfaceVariantDark,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        } else if (tokenSearchResults.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (tokenSearchQuery.isBlank()) {
                                        "Type a token name above and tap Search to find official tokens."
                                    } else {
                                        "No tokens matched \"$tokenSearchQuery\". Try another name, type, or P/T (e.g. \"1/1 Spirit\")."
                                    },
                                    color = ArenaOnSurfaceVariantDark,
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            val pairedRows = remember(tokenSearchResults) {
                                tokenSearchResults.chunked(2)
                            }
                            LazyColumn(
                                state = searchListState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .arenaLazyVerticalScrollbar(searchListState),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(pairedRows, key = { row -> row.joinToString("_") { it.oracleId } }) { rowCards ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowCards.forEach { tokenCard ->
                                            val ptBadge = if (!tokenCard.power.isNullOrBlank() && !tokenCard.toughness.isNullOrBlank()) {
                                                "${tokenCard.power}/${tokenCard.toughness}"
                                            } else {
                                                null
                                            }
                                            Surface(
                                                onClick = {
                                                    onSpawnOracleToken(
                                                        selectedControllerId,
                                                        tokenCard,
                                                        quantity,
                                                        enterTapped
                                                    )
                                                    onDismiss()
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                color = ArenaSurfaceContainerDark,
                                                border = BorderStroke(1.dp, ArenaCyan.copy(alpha = 0.42f)),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(8.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    if (!tokenCard.imageUriNormal.isNullOrBlank()) {
                                                        AsyncImage(
                                                            model = tokenCard.imageUriNormal,
                                                            contentDescription = tokenCard.name,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier
                                                                .width(46.dp)
                                                                .height(64.dp)
                                                                .clip(RoundedCornerShape(6.dp))
                                                                .border(
                                                                    0.8.dp,
                                                                    ArenaOutlineDark,
                                                                    RoundedCornerShape(6.dp)
                                                                )
                                                        )
                                                    } else {
                                                        Box(
                                                            modifier = Modifier
                                                                .width(46.dp)
                                                                .height(64.dp)
                                                                .clip(RoundedCornerShape(6.dp))
                                                                .background(ArenaSurfaceLowDark)
                                                                .border(
                                                                    0.8.dp,
                                                                    ArenaOutlineDark,
                                                                    RoundedCornerShape(6.dp)
                                                                ),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = ArenaIcons.Sparkles,
                                                                contentDescription = null,
                                                                tint = ArenaGold,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                    }

                                                    Column(
                                                        modifier = Modifier.weight(1f),
                                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = tokenCard.name,
                                                                fontSize = 12.sp,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                color = Color.White,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                            if (ptBadge != null) {
                                                                ArenaStatusPill(
                                                                    text = ptBadge,
                                                                    color = ArenaGold,
                                                                    monospace = true
                                                                )
                                                            }
                                                        }
                                                        Text(
                                                            text = tokenCard.typeLine,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = ArenaCyan,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        if (!tokenCard.oracleText.isNullOrBlank()) {
                                                            Text(
                                                                text = tokenCard.oracleText.replace("\n", " • "),
                                                                fontSize = 9.5.sp,
                                                                color = ArenaOnSurfaceVariantDark,
                                                                maxLines = 2,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        if (rowCards.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.55f)
                                .fillMaxHeight()
                                .verticalScrollWithIndicator(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            InspectorSectionLabel("QUICK PRESETS (SPAWNS ×$quantity)")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                COMMON_TOKEN_PRESETS.forEach { preset ->
                                    val ptLabel = if (preset.power != null && preset.toughness != null) {
                                        " (${preset.power}/${preset.toughness})"
                                    } else {
                                        ""
                                    }
                                    Surface(
                                        onClick = {
                                            onCreateTokens(
                                                selectedControllerId,
                                                preset.name,
                                                preset.typeLine,
                                                preset.power,
                                                preset.toughness,
                                                preset.oracleText.ifBlank { null },
                                                quantity,
                                                enterTapped
                                            )
                                            onDismiss()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = ArenaSurfaceContainerDark,
                                        border = BorderStroke(1.dp, preset.accent.copy(alpha = 0.5f))
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                        ) {
                                            Text(
                                                text = "${preset.name}$ptLabel",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = preset.accent
                                            )
                                            Text(
                                                text = preset.typeLine.removePrefix("Token "),
                                                fontSize = 9.sp,
                                                color = ArenaOnSurfaceVariantDark
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .weight(0.45f)
                                .fillMaxHeight(),
                            shape = RoundedCornerShape(12.dp),
                            color = ArenaSurfaceLowDark,
                            border = BorderStroke(1.dp, ArenaOutlineVariantDark)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp)
                                    .verticalScrollWithIndicator(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                InspectorSectionLabel("CUSTOM TOKEN")
                                OutlinedTextField(
                                    value = customName,
                                    onValueChange = { customName = it },
                                    label = { Text("Token Name", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = customType,
                                    onValueChange = { customType = it },
                                    label = { Text("Type Line", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = customPower,
                                        onValueChange = { customPower = it },
                                        label = { Text("Power", fontSize = 11.sp) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = customToughness,
                                        onValueChange = { customToughness = it },
                                        label = { Text("Toughness", fontSize = 11.sp) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                OutlinedTextField(
                                    value = customText,
                                    onValueChange = { customText = it },
                                    label = { Text("Abilities / Oracle Text", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        onCreateTokens(
                                            selectedControllerId,
                                            customName,
                                            customType,
                                            customPower.takeIf { it.isNotBlank() },
                                            customToughness.takeIf { it.isNotBlank() },
                                            customText.takeIf { it.isNotBlank() },
                                            quantity,
                                            enterTapped
                                        )
                                        onDismiss()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Spawn ×$quantity Custom Token", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
