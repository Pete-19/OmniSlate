package com.omnislate.app.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.omnislate.app.ui.theme.ArenaCyan
import com.omnislate.app.ui.theme.ArenaOnSurfaceVariantDark
import com.omnislate.app.ui.theme.ArenaSurfaceDark
import kotlinx.coroutines.launch
import java.util.Locale

enum class HelpGuideTab(val label: String) {
    TABLETOP("Tabletop"),
    BASICS("Basics"),
    DECKS("Decks & DB"),
    MULTIPLAYER("Multiplayer")
}

private enum class HelpAccent {
    PRIMARY,
    SECONDARY,
    TERTIARY
}

private data class HelpGuideItem(
    val badge: String,
    val title: String,
    val detail: String,
    val accent: HelpAccent = HelpAccent.PRIMARY
)

private data class HelpGuideSection(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: HelpAccent,
    val items: List<HelpGuideItem>
)

private val CORE_GESTURE_ITEMS = listOf(
    HelpGuideItem(
        badge = "TAP",
        title = "Tap / Untap Card",
        detail = "Tap your battlefield cards to tap or untap. In P2P, tapping an opponent's card inspects it.",
        accent = HelpAccent.PRIMARY
    ),
    HelpGuideItem(
        badge = "HOLD",
        title = "Inspect, Counters & Actions",
        detail = "Long-press any card to read oracle text, edit +/- counter pills, transform DFCs, turn face-down, attach, or move zones.",
        accent = HelpAccent.SECONDARY
    ),
    HelpGuideItem(
        badge = "DRAG",
        title = "Draw Targeting Arrow",
        detail = "Drag from a battlefield card onto another card or life badge to draw an arrow — it does not freely reposition cards.",
        accent = HelpAccent.TERTIARY
    ),
    HelpGuideItem(
        badge = "SWIPE UP",
        title = "Quick-Play From Hand",
        detail = "Swipe up on a card in your hand dock to play permanents straight to Battlefield or non-permanents to the Stack.",
        accent = HelpAccent.PRIMARY
    ),
    HelpGuideItem(
        badge = "2× TAP",
        title = "Draw 1 / Library Menu",
        detail = "Double-tap the Library tile to draw 1 card. Single-tap (or hold) opens Scry, Search, Draw/Mill, Reveal Top, and Shuffle.",
        accent = HelpAccent.SECONDARY
    ),
    HelpGuideItem(
        badge = "LOCK",
        title = "Mana Pool & Life Counters",
        detail = "Tap mana pips for +1, hold (or tap −) for −1, and lock the pool to carry mana across steps. Tap or hold a life badge for Poison, Commander damage, and Storm.",
        accent = HelpAccent.PRIMARY
    )
)

private fun buildHelpSections(tab: HelpGuideTab): List<HelpGuideSection> = when (tab) {
    HelpGuideTab.TABLETOP -> listOf(
        HelpGuideSection(
            title = "Card & Battlefield Gestures",
            subtitle = "How direct touch actions behave on the playmat",
            icon = ArenaIcons.Target,
            accent = HelpAccent.PRIMARY,
            items = CORE_GESTURE_ITEMS.take(3) + listOf(
                HelpGuideItem(
                    badge = "LANES",
                    title = "Frontline & Lands / Support",
                    detail = "Cards automatically organize into Frontline and Lands & Support lanes, with attached Auras/Equipment grouped under their host.",
                    accent = HelpAccent.SECONDARY
                ),
                HelpGuideItem(
                    badge = "STACK",
                    title = "The Stack & Arrows",
                    detail = "Spells placed on the Stack appear in the overlay drawer. Clear active targeting arrows from the center divider strip.",
                    accent = HelpAccent.TERTIARY
                )
            )
        ),
        HelpGuideSection(
            title = "Hand Dock & Spread View",
            subtitle = "Fast casting, sorting, and mulligans",
            icon = ArenaIcons.Cards,
            accent = HelpAccent.SECONDARY,
            items = listOf(
                CORE_GESTURE_ITEMS[3],
                HelpGuideItem(
                    badge = "TAP",
                    title = "Quick-Cast Action Bar",
                    detail = "Tap a hand card to reveal Play, Tapped, To Stack / Cast Spell, Face-Down, Reveal, Inspect, Discard, Bottom Lib, and Exile FD.",
                    accent = HelpAccent.PRIMARY
                ),
                HelpGuideItem(
                    badge = "SPREAD",
                    title = "Full Hand Spread & Tools",
                    detail = "Open the spread view to browse your hand in a larger layout, sort cards, mulligan to 7, discard at random, or reveal your hand.",
                    accent = HelpAccent.SECONDARY
                )
            )
        ),
        HelpGuideSection(
            title = "Right Command Hub",
            subtitle = "Library, zones, mana pool, and life tracking",
            icon = ArenaIcons.Layers,
            accent = HelpAccent.PRIMARY,
            items = listOf(
                CORE_GESTURE_ITEMS[4],
                CORE_GESTURE_ITEMS[5],
                HelpGuideItem(
                    badge = "ZONES",
                    title = "CMD / GY / EXILE / SB Tiles",
                    detail = "Tap compact tiles under Library to browse and pull cards from Command Zone (with commander tax), Graveyard, Exile, or Sideboard.",
                    accent = HelpAccent.SECONDARY
                ),
                HelpGuideItem(
                    badge = "UNDO",
                    title = "Top Strip: Undo, Chat & Menu",
                    detail = "Undo reverses recent eligible moves, Chat opens room messages with unread badges, and ☰ holds extra match tools.",
                    accent = HelpAccent.TERTIARY
                )
            )
        ),
        HelpGuideSection(
            title = "Phase Rail, Priority & ☰ Menu",
            subtitle = "Turn pacing, responses, and tucked-away utilities",
            icon = ArenaIcons.Bolt,
            accent = HelpAccent.TERTIARY,
            items = listOf(
                HelpGuideItem(
                    badge = "T# TIMER",
                    title = "Tap Turn Badge for Action Log",
                    detail = "The turn counter and live clock at the top of the left rail opens the full match Action Log.",
                    accent = HelpAccent.SECONDARY
                ),
                HelpGuideItem(
                    badge = "⚡ RESP",
                    title = "Priority Response Pings",
                    detail = "On your turn, tap any phase directly, Step ›, or PASS. On an opponent's turn in P2P, PASS and Step › switch to ⚡ Response! alerts.",
                    accent = HelpAccent.TERTIARY
                ),
                HelpGuideItem(
                    badge = "☰ MENU",
                    title = "Tokens, Dice & Match Options",
                    detail = "Create Oracle or custom tokens, roll dice / flip coins, pick who goes first on Turn 1, customize the playmat, or swap decks in the room.",
                    accent = HelpAccent.PRIMARY
                ),
                HelpGuideItem(
                    badge = "3–4P POD",
                    title = "Multi-Opponent Switching",
                    detail = "In 3–4 player games, use the pod switcher strip to view all opponents split or focus closely on a single seat.",
                    accent = HelpAccent.SECONDARY
                )
            )
        )
    )

    HelpGuideTab.BASICS -> listOf(
        HelpGuideSection(
            title = "Manual Tabletop Sandbox",
            subtitle = "Like paper Magic or Cockatrice — built for touch",
            icon = ArenaIcons.Swords,
            accent = HelpAccent.PRIMARY,
            items = listOf(
                HelpGuideItem(
                    badge = "SANDBOX",
                    title = "No Rules Engine or Auto-Tapper",
                    detail = "You already know Magic — OmniSlate stays out of your way. You move cards, tap lands, float mana, adjust life, and resolve triggers manually.",
                    accent = HelpAccent.PRIMARY
                ),
                HelpGuideItem(
                    badge = "GOLD",
                    title = "Solo Goldfishing (2–4 Seats)",
                    detail = "Test opening hands or play out multi-seat boards from Play & Decks. In solo mode you can inspect and control every seat's zones.",
                    accent = HelpAccent.SECONDARY
                ),
                HelpGuideItem(
                    badge = "P2P",
                    title = "Fair Hidden Zones in Multiplayer",
                    detail = "In live P2P games, opponent hands, libraries, and face-down cards stay masked, and only the active player advances phases.",
                    accent = HelpAccent.TERTIARY
                )
            )
        ),
        HelpGuideSection(
            title = "Match Persistence & Feel",
            subtitle = "Pick up games later and tune the playmat",
            icon = ArenaIcons.Sparkles,
            accent = HelpAccent.SECONDARY,
            items = listOf(
                HelpGuideItem(
                    badge = "SAVE",
                    title = "Automatic Match Save & Resume",
                    detail = "Leaving the tabletop saves your game state so you can resume solo matches from Home or coordinate P2P resumes in Multiplayer.",
                    accent = HelpAccent.PRIMARY
                ),
                HelpGuideItem(
                    badge = "MAT",
                    title = "Commander Backdrop & Textures",
                    detail = "By default your deck's Commander or Cover Card powers the playmat art, layered with procedural surface textures and card sleeves.",
                    accent = HelpAccent.SECONDARY
                ),
                HelpGuideItem(
                    badge = "TOUCH",
                    title = "Haptics & Tap Ripple Styles",
                    detail = "Tune haptic strength, tap ripple intensity, and ripple styles (with a live preview pad) in Settings → Appearance & Themes.",
                    accent = HelpAccent.TERTIARY
                )
            )
        )
    )

    HelpGuideTab.DECKS -> listOf(
        HelpGuideSection(
            title = "Offline Scryfall Oracle Database",
            subtitle = "Local search, legality, tokens, and art cache",
            icon = ArenaIcons.Database,
            accent = HelpAccent.SECONDARY,
            items = listOf(
                HelpGuideItem(
                    badge = "AUTO",
                    title = "Background Catalog Sync",
                    detail = "When online, OmniSlate checks Scryfall on app open and updates the local database automatically. You can also sync manually in Cards & DB.",
                    accent = HelpAccent.SECONDARY
                ),
                HelpGuideItem(
                    badge = "SEARCH",
                    title = "Offline Filtering & Tokens",
                    detail = "Filter cards by name, color identity, mana value, type, rules text, and format legality — even offline. Card art caches up to 250 MB.",
                    accent = HelpAccent.PRIMARY
                )
            )
        ),
        HelpGuideSection(
            title = "Importing, Building & Backups",
            subtitle = "Bring lists from any tool and protect your collection",
            icon = ArenaIcons.Folder,
            accent = HelpAccent.PRIMARY,
            items = listOf(
                HelpGuideItem(
                    badge = "IMPORT",
                    title = "Multi-Format Deck Support",
                    detail = "Paste plaintext (MTGA, Moxfield, Archidekt), import a deck URL, or load .cod (Cockatrice), .dek (MTGO), .mwDeck, .dec, .json, and .csv files.",
                    accent = HelpAccent.PRIMARY
                ),
                HelpGuideItem(
                    badge = "DECK BOX",
                    title = "Commander, Art & Theme Profiles",
                    detail = "Pick preferred printings in the editor, set Commander / Cover art on Home, and assign per-deck playmat and sleeve profiles via the deck gear icon.",
                    accent = HelpAccent.SECONDARY
                ),
                HelpGuideItem(
                    badge = "BACKUP",
                    title = "Link a User Backup Folder",
                    detail = "In Settings → Deck Backup & Sync Folder, link a device folder so decks auto-back up outside private app storage and survive reinstalls.",
                    accent = HelpAccent.TERTIARY
                )
            )
        )
    )

    HelpGuideTab.MULTIPLAYER -> listOf(
        HelpGuideSection(
            title = "Direct Peer-to-Peer Lobby",
            subtitle = "2–4 player WebRTC — no accounts required",
            icon = ArenaIcons.People,
            accent = HelpAccent.SECONDARY,
            items = listOf(
                HelpGuideItem(
                    badge = "CODE",
                    title = "Permanent Friend Codes",
                    detail = "Set your display name in Multiplayer, share your Friend Code, and add friends once. Tap Scan to refresh who is online.",
                    accent = HelpAccent.PRIMARY
                ),
                HelpGuideItem(
                    badge = "HOST",
                    title = "Create a Game Room & Invite",
                    detail = "One player hosts the room, picks starting life / pod rules, and invites friends. Guests accept the top invite banner to join and ready a deck.",
                    accent = HelpAccent.SECONDARY
                )
            )
        ),
        HelpGuideSection(
            title = "During & Between Matches",
            subtitle = "Re-syncs, away players, and saving pods",
            icon = ArenaIcons.Refresh,
            accent = HelpAccent.PRIMARY,
            items = listOf(
                HelpGuideItem(
                    badge = "AWAY",
                    title = "Non-Blocking Away Notices",
                    detail = "Switching apps never freezes the table. Others see a subtle Away banner, and boards resync cleanly when players return.",
                    accent = HelpAccent.SECONDARY
                ),
                HelpGuideItem(
                    badge = "SYNC",
                    title = "Guest Re-Sync From Host",
                    detail = "If your connection hiccups mid-game, open ☰ → Re-Sync Board from Host to pull the latest authoritative table state.",
                    accent = HelpAccent.PRIMARY
                ),
                HelpGuideItem(
                    badge = "RESUME",
                    title = "Swap Decks or Resume Later",
                    detail = "Hosts can return the whole pod to the Game Room to swap decks/sideboards, or reopen a saved multiplayer match from the Multiplayer tab.",
                    accent = HelpAccent.TERTIARY
                )
            )
        )
    )
}

@Composable
private fun resolveAccentColor(accent: HelpAccent): Color = when (accent) {
    HelpAccent.PRIMARY -> MaterialTheme.colorScheme.primary
    HelpAccent.SECONDARY -> MaterialTheme.colorScheme.secondary
    HelpAccent.TERTIARY -> MaterialTheme.colorScheme.tertiary
}

@Composable
private fun resolveAccentContainer(accent: HelpAccent): Color = when (accent) {
    HelpAccent.PRIMARY -> MaterialTheme.colorScheme.primaryContainer
    HelpAccent.SECONDARY -> MaterialTheme.colorScheme.secondaryContainer
    HelpAccent.TERTIARY -> MaterialTheme.colorScheme.tertiaryContainer
}

@Composable
fun FirstLaunchIntroDialog(
    cardCount: Int,
    isSyncingOracle: Boolean,
    onOpenCardsAndDb: () -> Unit,
    onOpenFullGuide: () -> Unit,
    onStartPractice: () -> Unit,
    onFinish: () -> Unit
) {
    val pageCount = 4
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { pageCount })
    val scope = rememberCoroutineScope()

    Dialog(
        onDismissRequest = onFinish,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)),
            tonalElevation = 8.dp,
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .widthIn(max = 560.dp)
                .fillMaxHeight(0.84f)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.28f)
                                )
                            )
                        )
                        .padding(start = 18.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = ArenaIcons.Cards,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Quick Tour",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Step ${pagerState.currentPage + 1} of $pageCount • Built for MTG players",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    TextButton(onClick = onFinish) {
                        Text(
                            text = "Skip",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

                // Swipeable slides
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { page ->
                    val scrollState = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScrollWithIndicator(
                                state = scrollState,
                                thumbColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            )
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when (page) {
                            0 -> IntroSlideSandbox {
                                onFinish()
                                onStartPractice()
                            }
                            1 -> IntroSlideCardsAndDecks(
                                cardCount = cardCount,
                                isSyncingOracle = isSyncingOracle,
                                onOpenCardsAndDb = {
                                    onFinish()
                                    onOpenCardsAndDb()
                                }
                            )
                            2 -> IntroSlideCoreGestures {
                                onFinish()
                                onStartPractice()
                            }
                            else -> IntroSlideMultiplayerAndBackups(
                                onOpenFullGuide = {
                                    onFinish()
                                    onOpenFullGuide()
                                }
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

                // Footer navigation
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(modifier = Modifier.widthIn(min = 74.dp)) {
                        if (pagerState.currentPage > 0) {
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("Back", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(pageCount) { index ->
                            val isSelected = pagerState.currentPage == index
                            val dotWidth by animateDpAsState(
                                targetValue = if (isSelected) 20.dp else 7.dp,
                                label = "introDotWidth"
                            )
                            Box(
                                modifier = Modifier
                                    .height(7.dp)
                                    .width(dotWidth)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    )
                                    .clickable {
                                        scope.launch { pagerState.animateScrollToPage(index) }
                                    }
                            )
                        }
                    }

                    val isLastPage = pagerState.currentPage == pageCount - 1
                    Button(
                        onClick = {
                            if (isLastPage) {
                                onFinish()
                            } else {
                                scope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                }
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = if (isLastPage) "Get Started" else "Next",
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IntroSlideHeader(
    icon: ImageVector,
    accent: HelpAccent,
    eyebrow: String,
    title: String,
    subtitle: String
) {
    val accentColor = resolveAccentColor(accent)
    val accentBg = resolveAccentContainer(accent)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = accentBg.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
            modifier = Modifier.size(46.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = eyebrow.uppercase(Locale.US),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
                color = accentColor
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
    Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun PracticeButton(onStartPractice: () -> Unit) {
    FilledTonalButton(
        onClick = onStartPractice,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Icon(ArenaIcons.Target, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("Practice controls", fontWeight = FontWeight.ExtraBold)
            Text("4 topics • Uses synced cards", style = MaterialTheme.typography.labelSmall)
        }
        Text("Start ›", fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun IntroSlideSandbox(onStartPractice: () -> Unit) {
    IntroSlideHeader(
        icon = ArenaIcons.Swords,
        accent = HelpAccent.PRIMARY,
        eyebrow = "Welcome to OmniSlate",
        title = "Tabletop controls",
        subtitle = "Practice the gestures you need with synced cards. Jump to any topic without changing your decks or saves."
    )

    PracticeButton(onStartPractice)

    IntroHighlightCard(
        icon = ArenaIcons.Play,
        accent = HelpAccent.PRIMARY,
        title = "Solo Goldfishing (2–4 Seats)",
        body = "Test hands or play multiple seats from Play & Decks. In solo mode you can freely inspect and control every seat's zones."
    )
    IntroHighlightCard(
        icon = ArenaIcons.People,
        accent = HelpAccent.SECONDARY,
        title = "Direct 2–4P Multiplayer",
        body = "In live peer-to-peer matches, opponent hands, libraries, and face-down cards stay hidden, and turn phases lock to the active player."
    )
    IntroHighlightCard(
        icon = ArenaIcons.Sparkles,
        accent = HelpAccent.TERTIARY,
        title = "Built for Commander & 60-Card",
        body = "Includes Partner commander damage, tax badges, custom counters, DFC transforms, tokens, playmat textures, and configurable haptics."
    )
}

@Composable
private fun IntroSlideCardsAndDecks(
    cardCount: Int,
    isSyncingOracle: Boolean,
    onOpenCardsAndDb: () -> Unit
) {
    IntroSlideHeader(
        icon = ArenaIcons.Database,
        accent = HelpAccent.SECONDARY,
        eyebrow = "Quick Setup",
        title = "Offline Cards & Deck Import",
        subtitle = "OmniSlate uses an offline Scryfall Oracle database for instant card lookup, token spawning, and deck legality checks."
    )

    val statusColor = when {
        cardCount > 0 -> MaterialTheme.colorScheme.primary
        isSyncingOracle -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.tertiary
    }
    val statusText = when {
        isSyncingOracle -> "Syncing Scryfall Oracle catalog in background..."
        cardCount > 0 -> String.format(Locale.US, "Oracle DB ready • %,d cards indexed", cardCount)
        else -> "Auto-syncs on app open when online (or tap Sync in Cards & DB)"
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = statusColor.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (cardCount > 0) ArenaIcons.Check else ArenaIcons.Database,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }

    IntroHighlightCard(
        icon = ArenaIcons.Clipboard,
        accent = HelpAccent.PRIMARY,
        title = "Paste Lists, URLs & Files",
        body = "Import plaintext (MTGA, Moxfield, Archidekt), deck URLs, .cod (Cockatrice), .dek (MTGO), .mwDeck, .dec, .json, and .csv in Cards & DB."
    )
    IntroHighlightCard(
        icon = ArenaIcons.Crown,
        accent = HelpAccent.SECONDARY,
        title = "Pick Printings, Cover & Theme",
        body = "Your deck's Commander or Cover Card becomes your tabletop playmat by default. Override it or set a per-deck theme anytime."
    )

    FilledTonalButton(
        onClick = onOpenCardsAndDb,
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = ArenaIcons.Database,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text("Go to Cards & DB Now", fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun IntroSlideCoreGestures(onStartPractice: () -> Unit) {
    IntroSlideHeader(
        icon = ArenaIcons.Target,
        accent = HelpAccent.TERTIARY,
        eyebrow = "Tabletop Controls",
        title = "6 Key Board Gestures",
        subtitle = "Most controls are one gesture away. Keep in mind that dragging a battlefield card draws a targeting arrow instead of moving it."
    )

    PracticeButton(onStartPractice)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CORE_GESTURE_ITEMS.forEach { item ->
            HelpGuideItemRow(item = item, compact = true)
        }
    }
}

@Composable
private fun IntroSlideMultiplayerAndBackups(
    onOpenFullGuide: () -> Unit
) {
    IntroSlideHeader(
        icon = ArenaIcons.People,
        accent = HelpAccent.SECONDARY,
        eyebrow = "Play Anywhere",
        title = "P2P Multiplayer & Backups",
        subtitle = "Play directly with friends over serverless WebRTC — no account or login required."
    )

    IntroHighlightCard(
        icon = ArenaIcons.Globe,
        accent = HelpAccent.SECONDARY,
        title = "Share Your Permanent Friend Code",
        body = "Open Multiplayer, set a display name, and exchange Friend Codes. One player hosts a Game Room and invites the pod."
    )
    IntroHighlightCard(
        icon = ArenaIcons.Save,
        accent = HelpAccent.PRIMARY,
        title = "Auto-Save & Re-Sync",
        body = "Matches save automatically when you leave the table. In P2P, guests can open ☰ → Re-Sync Board from Host if a connection drops."
    )
    IntroHighlightCard(
        icon = ArenaIcons.Folder,
        accent = HelpAccent.TERTIARY,
        title = "Keep Decks Safe Across Reinstalls",
        body = "Link a device folder in Settings → Deck Backup & Sync Folder to automatically back up and restore your decks."
    )

    OutlinedButton(
        onClick = onOpenFullGuide,
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = ArenaIcons.Help,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text("Browse Full Controls & Help Guide", fontWeight = FontWeight.Bold)
    }

    Text(
        text = "Tip: Tap ? on Home or ☰ → Controls & Help mid-match anytime.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun IntroHighlightCard(
    icon: ImageVector,
    accent: HelpAccent,
    title: String,
    body: String
) {
    val accentColor = resolveAccentColor(accent)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accentColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun HelpAndControlsDialog(
    initialTab: HelpGuideTab = HelpGuideTab.BASICS,
    isInMatch: Boolean = false,
    onReplayIntro: (() -> Unit)? = null,
    onStartPractice: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var selectedTabName by rememberSaveable(initialTab) { mutableStateOf(initialTab.name) }
    val selectedTab = HelpGuideTab.entries.firstOrNull { it.name == selectedTabName } ?: initialTab
    val sections = remember(selectedTab) { buildHelpSections(selectedTab) }
    val contentScroll = rememberScrollState()
    val tabsScroll = rememberScrollState()
    LaunchedEffect(selectedTab) {
        contentScroll.scrollTo(0)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val isWideLayout = maxWidth >= 600.dp
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                ),
                tonalElevation = 8.dp,
                shadowElevation = 16.dp,
                modifier = Modifier
                    .fillMaxWidth(if (isWideLayout) 0.90f else 0.94f)
                    .widthIn(max = 880.dp)
                    .fillMaxHeight(if (isWideLayout) 0.90f else 0.86f)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = 16.dp,
                                end = 8.dp,
                                top = if (isWideLayout) 8.dp else 12.dp,
                                bottom = if (isWideLayout) 6.dp else 8.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier.size(if (isWideLayout) 32.dp else 36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = ArenaIcons.Help,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = if (isInMatch) "Tabletop Controls & Help" else "Controls & Help Guide",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Quick reference for gestures, decks, and P2P multiplayer",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = ArenaIcons.Close,
                                contentDescription = "Close help guide",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // Tab pills
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScrollWithIndicator(
                                state = tabsScroll,
                                thickness = 2.dp,
                                thumbColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            )
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HelpGuideTab.entries.forEach { tab ->
                            val isSelected = tab == selectedTab
                            Surface(
                                onClick = { selectedTabName = tab.name },
                                shape = RoundedCornerShape(999.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.2.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                )
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

                    // Body: 2-column grid in landscape / wide screens, 1-column in portrait
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScrollWithIndicator(
                                state = contentScroll,
                                thumbColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            )
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isWideLayout && sections.size >= 2) {
                            val leftSections = sections.filterIndexed { idx, _ -> idx % 2 == 0 }
                            val rightSections = sections.filterIndexed { idx, _ -> idx % 2 == 1 }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    leftSections.forEach { section ->
                                        HelpGuideSectionCard(section = section, compact = true)
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rightSections.forEach { section ->
                                        HelpGuideSectionCard(section = section, compact = true)
                                    }
                                }
                            }
                        } else {
                            sections.forEach { section ->
                                HelpGuideSectionCard(section = section, compact = false)
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

                    if (onStartPractice != null) {
                        Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(top = 8.dp)) {
                            PracticeButton {
                                onDismiss()
                                onStartPractice()
                            }
                        }
                    }
                    // Footer
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = 14.dp,
                                vertical = if (isWideLayout) 7.dp else 10.dp
                            ),
                        horizontalArrangement = if (onReplayIntro != null) {
                            Arrangement.SpaceBetween
                        } else {
                            Arrangement.End
                        },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onReplayIntro != null) {
                            TextButton(
                                onClick = {
                                    onDismiss()
                                    onReplayIntro()
                                }
                            ) {
                                Icon(
                                    imageVector = ArenaIcons.Play,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text("Replay Quick Tour", fontWeight = FontWeight.Bold)
                            }
                        }
                        Button(
                            onClick = onDismiss,
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp)
                        ) {
                            Text("Done", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HelpGuideSectionCard(
    section: HelpGuideSection,
    compact: Boolean
) {
    val accentColor = resolveAccentColor(section.accent)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(if (compact) 11.dp else 13.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 9.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accentColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = section.icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = section.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = section.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            section.items.forEach { item ->
                HelpGuideItemRow(item = item, compact = compact)
            }
        }
    }
}

@Composable
private fun HelpGuideItemRow(
    item: HelpGuideItem,
    compact: Boolean
) {
    val accentColor = resolveAccentColor(item.accent)
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.7f),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 9.dp else 10.dp,
                vertical = if (compact) 7.dp else 8.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = accentColor.copy(alpha = 0.16f),
                border = BorderStroke(0.9.dp, accentColor.copy(alpha = 0.48f)),
                modifier = Modifier.widthIn(min = if (compact) 64.dp else 70.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = item.badge,
                        fontSize = if (compact) 8.5.sp else 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = item.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun GettingStartedChecklistCard(
    cardCount: Int,
    isSyncingOracle: Boolean,
    savedDecksCount: Int,
    hasActiveDeck: Boolean,
    hasLearnedControls: Boolean,
    isBackupFolderLinked: Boolean,
    onSyncOracle: () -> Unit,
    onAddDeck: () -> Unit,
    onStartPractice: () -> Unit,
    onLinkBackupFolder: () -> Unit,
    onOpenHelpGuide: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val stepDbDone = cardCount > 0
    val stepDeckDone = savedDecksCount > 0 || hasActiveDeck
    val completedCount = listOf(stepDbDone, stepDeckDone, hasLearnedControls).count { it }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.42f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = ArenaIcons.Sparkles,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Getting Started",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    ArenaStatusPill(
                        text = "$completedCount / 3",
                        color = MaterialTheme.colorScheme.secondary,
                        monospace = true
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    TextButton(
                        onClick = onOpenHelpGuide,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text(
                            text = "Controls",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Close,
                            contentDescription = "Dismiss getting started checklist",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { completedCount / 3f },
                color = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
            )

            GettingStartedStepRow(
                stepNumber = 1,
                title = "Sync Oracle Card Database",
                subtitle = when {
                    stepDbDone -> String.format(Locale.US, "%,d cards ready offline", cardCount)
                    isSyncingOracle -> "Syncing Scryfall cards in background..."
                    else -> "Full card art, rules text, and tokens"
                },
                isDone = stepDbDone,
                actionLabel = if (isSyncingOracle) "View" else "Sync",
                onClick = onSyncOracle
            )

            GettingStartedStepRow(
                stepNumber = 2,
                title = "Import or Build a Deck",
                subtitle = if (stepDeckDone) {
                    if (savedDecksCount == 1) "1 deck saved" else "$savedDecksCount decks ready"
                } else {
                    "Import an official precon, paste text, URL, or file"
                },
                isDone = stepDeckDone,
                actionLabel = "Add Deck",
                onClick = onAddDeck
            )

            GettingStartedStepRow(
                stepNumber = 3,
                title = "Practice tabletop controls",
                subtitle = when {
                    hasLearnedControls -> "Practice complete"
                    stepDbDone -> "Cards, targeting, mana and life totals"
                    else -> "Available after card sync"
                },
                isDone = hasLearnedControls,
                actionLabel = "Practice",
                onClick = onStartPractice
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !isBackupFolderLinked, onClick = onLinkBackupFolder)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isBackupFolderLinked) ArenaIcons.Check else ArenaIcons.Folder,
                        contentDescription = null,
                        tint = if (isBackupFolderLinked) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isBackupFolderLinked) {
                            "Optional: Deck backup folder linked"
                        } else {
                            "Optional: Link a folder so decks survive reinstalls"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!isBackupFolderLinked) {
                    Text(
                        text = "Link ›",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun GettingStartedStepRow(
    stepNumber: Int,
    title: String,
    subtitle: String,
    isDone: Boolean,
    actionLabel: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val activeColor = if (isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = if (isDone) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = 0.9.dp,
            color = if (isDone) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .clickable(enabled = !isDone && enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = if (isDone) activeColor else activeColor.copy(alpha = 0.14f),
                border = if (isDone) null else BorderStroke(1.dp, activeColor.copy(alpha = 0.5f)),
                modifier = Modifier.size(22.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isDone) {
                        Icon(
                            imageVector = ArenaIcons.Check,
                            contentDescription = "Completed",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(13.dp)
                        )
                    } else {
                        Text(
                            text = stepNumber.toString(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = activeColor
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isDone || enabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!isDone) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (enabled) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    border = BorderStroke(
                        0.8.dp,
                        if (enabled) {
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    )
                ) {
                    Text(
                        text = "$actionLabel ›",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (enabled) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                        },
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun TabletopQuickControlsTipBanner(
    onOpenControls: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onOpenControls,
        shape = RoundedCornerShape(14.dp),
        color = ArenaSurfaceDark.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, ArenaCyan.copy(alpha = 0.65f)),
        shadowElevation = 6.dp,
        modifier = modifier.widthIn(max = 520.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = ArenaIcons.Help,
                contentDescription = null,
                tint = ArenaCyan,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = "Tap: Tap/Untap • Hold: Inspect • Drag: Arrow • Swipe Up: Play",
                fontSize = 9.8.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            ArenaStatusPill(
                text = "Controls ›",
                color = ArenaCyan,
                onClick = onOpenControls
            )
            Icon(
                imageVector = ArenaIcons.Close,
                contentDescription = "Dismiss controls tip",
                tint = ArenaOnSurfaceVariantDark,
                modifier = Modifier
                    .size(14.dp)
                    .clickable(onClick = onDismiss)
            )
        }
    }
}
