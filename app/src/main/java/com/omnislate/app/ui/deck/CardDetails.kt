package com.omnislate.app.ui.deck

import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.omnislate.app.data.local.OracleCard
import com.omnislate.app.ui.ArenaCardPagerNavigationBar
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.ArenaSectionCard
import com.omnislate.app.ui.ArenaStatusPill
import com.omnislate.app.ui.CardNameAndManaHeader
import com.omnislate.app.ui.ManaCostPipsRow
import com.omnislate.app.ui.OracleTextWithInlineMana
import com.omnislate.app.ui.verticalScrollWithIndicator
import kotlinx.coroutines.launch

/**
 * Displays the card image LARGE and centered ABOVE all other card info,
 * with quick actions to flip DFCs, pick Art/Set/Version, or add directly into the active Deck Builder deck.
 */
@Composable
private fun LargeVerticalCardShowcase(
    card: OracleCard,
    deckEditorName: String,
    onAddMain: () -> Unit,
    onAddSideboard: () -> Unit,
    onSetCommander: () -> Unit,
    onPickVersion: (() -> Unit)? = null
) {
    var showBackFace by remember(card.oracleId) { mutableStateOf(false) }
    val activeImageUri = if (showBackFace && card.backImageUri != null) {
        card.backImageUri
    } else {
        card.imageUriNormal
    }

    var isLoadingImage by remember(activeImageUri) { mutableStateOf(false) }
    var imageErrorMessage by remember(activeImageUri) { mutableStateOf<String?>(null) }

    ArenaSectionCard {
        // 1. Large Card Image Centered on Top
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.96f)
                    .widthIn(max = 460.dp)
                    .aspectRatio(0.714f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                if (activeImageUri != null) {
                    AsyncImage(
                        model = activeImageUri,
                        contentDescription = card.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                        onLoading = {
                            isLoadingImage = true
                            imageErrorMessage = null
                        },
                        onSuccess = {
                            isLoadingImage = false
                            imageErrorMessage = null
                        },
                        onError = { state ->
                            isLoadingImage = false
                            val throwable = state.result.throwable
                            val reason = throwable.localizedMessage
                                ?: throwable.javaClass.simpleName
                            Log.e(
                                "LargeVerticalCardShowcase",
                                "Failed to load card image for '${card.name}' ($activeImageUri)",
                                throwable
                            )
                            imageErrorMessage = reason
                        }
                    )

                    if (isLoadingImage) {
                        CircularProgressIndicator(modifier = Modifier.size(34.dp))
                    } else if (imageErrorMessage != null) {
                        Text(
                            text = "Card image unavailable offline",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    Text(
                        text = "No Scryfall Image URI\n(Sync Oracle DB for Card Art)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (card.backImageUri != null) {
                    FilledTonalButton(
                        onClick = { showBackFace = !showBackFace },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (showBackFace) "Show Front Face" else "Flip Double-Faced",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                if (onPickVersion != null) {
                    FilledTonalButton(
                        onClick = onPickVersion,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Cards,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Art / Set / Version",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // 2. Card Details & Oracle Text Below the Large Image
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CardNameAndManaHeader(
                modifier = Modifier.fillMaxWidth(),
                name = {
                    Text(
                        text = card.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                },
                mana = {
                    if (!card.manaCost.isNullOrBlank()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            itemVerticalAlignment = Alignment.CenterVertically
                        ) {
                            ManaCostPipsRow(
                                manaCost = card.manaCost,
                                pipSize = 22.dp,
                                spacing = 3.dp
                            )
                            ArenaStatusPill(
                                text = "MV ${card.cmc.toInt()}",
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            )

            Text(
                text = card.typeLine,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.SemiBold
            )

            if (!card.oracleText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OracleTextWithInlineMana(
                        oracleText = card.oracleText,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (card.power != null && card.toughness != null) {
                    ArenaStatusPill(
                        text = "P/T ${card.power} / ${card.toughness}",
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (!card.allPartsJson.isNullOrBlank()) {
                    ArenaStatusPill(
                        text = "Has Linked Tokens / Parts",
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // 3. Direct Add-to-Deck Actions
        Text(
            text = "Add to Deck Builder (\"$deckEditorName\")",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onAddMain,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
            ) {
                Icon(
                    imageVector = ArenaIcons.Plus,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Maindeck", style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
            FilledTonalButton(
                onClick = onAddSideboard,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
            ) {
                Text("+ Sideboard", style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
            OutlinedButton(
                onClick = onSetCommander,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
            ) {
                Icon(
                    imageVector = ArenaIcons.Crown,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Cmdr", style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
    }
}


@Composable
internal fun CardDetailDialog(
    cards: List<OracleCard>,
    initialIndex: Int,
    deckEditorName: String,
    onPageChanged: (OracleCard) -> Unit,
    onAddMain: (OracleCard) -> Unit,
    onAddSideboard: (OracleCard) -> Unit,
    onSetCommander: (OracleCard) -> Unit,
    onPickVersion: (OracleCard) -> Unit,
    onDismiss: () -> Unit
) {
    if (cards.isEmpty()) return
    val safeInitial = initialIndex.coerceIn(0, cards.size - 1)
    val pagerState = rememberPagerState(initialPage = safeInitial) { cards.size }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(pagerState.currentPage, cards.size) {
        val current = cards.getOrNull(pagerState.currentPage)
        if (current != null) {
            onPageChanged(current)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f)
                .padding(vertical = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (cards.size > 1) {
                        ArenaCardPagerNavigationBar(
                            currentIndex = pagerState.currentPage,
                            totalCount = cards.size,
                            compact = true,
                            onSelectPage = { page ->
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(page.coerceIn(0, cards.size - 1))
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    FilledTonalButton(
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Close,
                            contentDescription = "Close",
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Close", style = MaterialTheme.typography.labelLarge)
                    }
                }

                HorizontalPager(
                    state = pagerState,
                    pageSpacing = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) { pageIndex ->
                    val pageCard = cards.getOrElse(pageIndex) { cards.first() }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScrollWithIndicator(rememberScrollState())
                    ) {
                        LargeVerticalCardShowcase(
                            card = pageCard,
                            deckEditorName = deckEditorName,
                            onAddMain = { onAddMain(pageCard) },
                            onAddSideboard = { onAddSideboard(pageCard) },
                            onSetCommander = { onSetCommander(pageCard) },
                            onPickVersion = { onPickVersion(pageCard) }
                        )
                    }
                }
            }
        }
    }
}
