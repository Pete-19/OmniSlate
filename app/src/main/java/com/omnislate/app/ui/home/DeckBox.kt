package com.omnislate.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.omnislate.app.data.persistence.SavedDeck
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.ManaSymbolPip

@Composable
internal fun SavedDeckOptionsGearButton(
    onRename: () -> Unit,
    onChangeCoverCard: () -> Unit,
    onConfigureThemeProfile: (() -> Unit)? = null,
    onDelete: () -> Unit,
    buttonSize: androidx.compose.ui.unit.Dp = 30.dp,
    iconSize: androidx.compose.ui.unit.Dp = 16.dp
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Box {
        IconButton(
            onClick = { menuExpanded = true },
            modifier = Modifier.size(buttonSize)
        ) {
            Icon(
                imageVector = ArenaIcons.Settings,
                contentDescription = "Deck options",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(iconSize)
            )
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("Rename Deck", style = MaterialTheme.typography.bodyMedium) },
                leadingIcon = {
                    Icon(
                        imageVector = ArenaIcons.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                onClick = {
                    menuExpanded = false
                    onRename()
                }
            )
            DropdownMenuItem(
                text = { Text("Change Cover Card", style = MaterialTheme.typography.bodyMedium) },
                leadingIcon = {
                    Icon(
                        imageVector = ArenaIcons.Image,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                onClick = {
                    menuExpanded = false
                    onChangeCoverCard()
                }
            )
            if (onConfigureThemeProfile != null) {
                DropdownMenuItem(
                    text = { Text("Deck Theme & Sleeve", style = MaterialTheme.typography.bodyMedium) },
                    leadingIcon = {
                        Icon(
                            imageVector = ArenaIcons.Sparkles,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onConfigureThemeProfile()
                    }
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Delete Deck",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = ArenaIcons.Trash,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                },
                onClick = {
                    menuExpanded = false
                    onDelete()
                }
            )
        }
    }
}

@Composable
internal fun ArenaDeckBoxCard(
    deck: SavedDeck,
    isActivePlayerDeck: Boolean,
    isSelectedAsOpponent: Boolean,
    onLoadForPlayer: () -> Unit,
    onEditDeck: () -> Unit,
    onToggleOpponentDeck: () -> Unit,
    onRename: () -> Unit,
    onChangeCoverCard: () -> Unit,
    onConfigureThemeProfile: () -> Unit = {},
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentBorder = when {
        isActivePlayerDeck -> MaterialTheme.colorScheme.primary
        isSelectedAsOpponent -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val lidTopColor = when {
        isActivePlayerDeck -> Color(0xFF2B3446)
        isSelectedAsOpponent -> Color(0xFF1A3142)
        else -> Color(0xFF1F2736)
    }
    val lidBottomColor = Color(0xFF121826)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF0E1420),
        border = BorderStroke(
            width = if (isActivePlayerDeck || isSelectedAsOpponent) 1.6.dp else 1.dp,
            color = accentBorder.copy(alpha = if (isActivePlayerDeck || isSelectedAsOpponent) 0.85f else 0.7f)
        ),
        shadowElevation = if (isActivePlayerDeck) 8.dp else 4.dp,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onLoadForPlayer() }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 1. Sculpted MTG Arena Deck Box Top Lid with Centered Thumb-Notch Cutout
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(lidTopColor, lidBottomColor)
                        )
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    // Subtle metallic highlight along lid top
                    drawLine(
                        color = accentBorder.copy(alpha = 0.45f),
                        start = Offset(0f, 1.dp.toPx()),
                        end = Offset(w, 1.dp.toPx()),
                        strokeWidth = 1.dp.toPx()
                    )
                    // Lid seam line with Arena-style center trapezoidal/curved thumb notch
                    val notchHalfW = 18.dp.toPx()
                    val notchDepth = 7.dp.toPx()
                    val cx = w * 0.5f
                    val seamPath = Path().apply {
                        moveTo(0f, h - 1f)
                        lineTo(cx - notchHalfW, h - 1f)
                        lineTo(cx - notchHalfW * 0.65f, h - notchDepth)
                        lineTo(cx + notchHalfW * 0.65f, h - notchDepth)
                        lineTo(cx + notchHalfW, h - 1f)
                        lineTo(w, h - 1f)
                    }
                    drawPath(
                        path = seamPath,
                        color = Color.Black.copy(alpha = 0.75f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.8.dp.toPx())
                    )
                    // Dark recess inside notch
                    val notchFill = Path().apply {
                        moveTo(cx - notchHalfW, h)
                        lineTo(cx - notchHalfW * 0.65f, h - notchDepth)
                        lineTo(cx + notchHalfW * 0.65f, h - notchDepth)
                        lineTo(cx + notchHalfW, h)
                        close()
                    }
                    drawPath(path = notchFill, color = Color(0xFF070B12))
                }
            }

            // 2. Deck Box Front Face: Zoomed Card Artwork Window + Floating Nameplate
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.08f)
                    .clip(RoundedCornerShape(0.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF1A2334), Color(0xFF0B101A))
                        )
                    )
            ) {
                val coverUri = deck.effectiveCoverImageUri
                if (!coverUri.isNullOrBlank()) {
                    // Zoom directly into MTG card illustration window (~12%..54% vertical, 17%..83% horizontal)
                    AsyncImage(
                        model = coverUri,
                        contentDescription = deck.coverCardName ?: deck.commanderName ?: deck.name,
                        contentScale = ContentScale.Crop,
                        alignment = BiasAlignment(0f, -0.92f),
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.52f
                                scaleY = 1.52f
                            }
                    )
                } else {
                    Icon(
                        imageVector = ArenaIcons.Cards,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier
                            .size(54.dp)
                            .align(Alignment.Center)
                    )
                }

                // Top lid drop-shadow for 3D box depth
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.68f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // Deep bottom scrim for razor-sharp nameplate readability
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.62f)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color(0xAA080D17),
                                    Color(0xF0080D17)
                                )
                            )
                        )
                )

                // Top-Left Active Status Pill(s)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isActivePlayerDeck) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f)
                        ) {
                            Text(
                                text = "EQUIPPED",
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (isSelectedAsOpponent) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.92f)
                        ) {
                            Text(
                                text = "OPP",
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (deck.hasCustomThemeProfile) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.92f)
                        ) {
                            Text(
                                text = "THEMED",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onTertiary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // Top-Right Options Gear (Rename, Change Cover Card, Deck Theme & Sleeve, Delete)
                Surface(
                    shape = CircleShape,
                    color = Color(0xAA0B101B),
                    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.22f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                ) {
                    SavedDeckOptionsGearButton(
                        onRename = onRename,
                        onChangeCoverCard = onChangeCoverCard,
                        onConfigureThemeProfile = onConfigureThemeProfile,
                        onDelete = onDelete,
                        buttonSize = 26.dp,
                        iconSize = 14.dp
                    )
                }

                // Bottom Centered Arena Nameplate: Mana Pips + Deck Name + Card Count
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (deck.colorIdentity.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            deck.colorIdentity.forEach { sym ->
                                ManaSymbolPip(symbol = sym, size = 15.dp)
                            }
                        }
                    }

                    Text(
                        text = deck.name,
                        style = MaterialTheme.typography.titleSmall.copy(
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.9f),
                                offset = Offset(0f, 1.5f),
                                blurRadius = 4f
                            )
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = "${deck.cardCount} cards • ${deck.formatLabel}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFCBD5E1),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 3. Compact Action Tray at Base of Deck Box
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF101726))
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isActivePlayerDeck) {
                    FilledTonalButton(
                        onClick = onLoadForPlayer,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(26.dp),
                        shape = RoundedCornerShape(7.dp)
                    ) {
                        Text("Equip", fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = onEditDeck,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(26.dp),
                    shape = RoundedCornerShape(7.dp)
                ) {
                    Text("Edit", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onToggleOpponentDeck,
                    border = BorderStroke(
                        1.dp,
                        if (isSelectedAsOpponent) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.outline
                        }
                    ),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(26.dp),
                    shape = RoundedCornerShape(7.dp)
                ) {
                    Text(
                        text = if (isSelectedAsOpponent) "✓ Opp" else "Opp",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isSelectedAsOpponent) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1
                    )
                }
            }
        }
    }
}

internal enum class DeckBoxSortOption(val label: String) {
    RECENTLY_UPDATED("Recently Updated"),
    NAME_ASC("Name (A–Z)"),
    NAME_DESC("Name (Z–A)"),
    CARD_COUNT_DESC("Most Cards"),
    AVG_CMC_ASC("Lowest Avg Mana")
}

internal enum class DeckBoxFilterOption(
    val label: String,
    val colorSymbol: String? = null
) {
    ALL("All Decks"),
    EQUIPPED_ONLY("Equipped / Opp"),
    COMMANDER("Commander (EDH)"),
    NON_COMMANDER("60-Card / Other"),
    COLOR_W("White", "W"),
    COLOR_U("Blue", "U"),
    COLOR_B("Black", "B"),
    COLOR_R("Red", "R"),
    COLOR_G("Green", "G"),
    COLOR_MULTICOLOR("Multicolor (2+)"),
    COLOR_COLORLESS("Colorless", "C")
}
