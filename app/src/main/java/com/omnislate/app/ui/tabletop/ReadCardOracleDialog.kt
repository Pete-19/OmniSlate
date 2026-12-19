package com.omnislate.app.ui.tabletop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.omnislate.app.ui.CardArtwork
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.ui.ArenaInlinePagerControl
import com.omnislate.app.ui.ArenaStatusPill
import com.omnislate.app.ui.CardNameAndManaHeader
import com.omnislate.app.ui.ManaSymbolPip
import com.omnislate.app.ui.OracleTextWithInlineMana
import com.omnislate.app.ui.parseManaSymbols
import com.omnislate.app.ui.theme.ArenaCardBackView
import com.omnislate.app.ui.theme.ArenaCyan
import com.omnislate.app.ui.theme.ArenaGold
import com.omnislate.app.ui.theme.ArenaOnSurfaceVariantDark
import com.omnislate.app.ui.theme.ArenaOutlineVariantDark
import com.omnislate.app.ui.theme.ArenaSurfaceDark
import com.omnislate.app.ui.theme.ArenaSurfaceHighDark
import com.omnislate.app.ui.theme.ArenaSurfaceLowDark
import com.omnislate.app.ui.theme.LocalCardSleeveId
import com.omnislate.app.ui.verticalScrollWithIndicator
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReadCardOracleDialog(
    card: CardInstance,
    cards: List<CardInstance> = listOf(card),
    initialIndex: Int = 0,
    maskIdentity: Boolean = false,
    isCardMasked: ((CardInstance) -> Boolean)? = null,
    onPageChanged: (CardInstance) -> Unit = {},
    onDismiss: () -> Unit
) {
    val activeCards = remember(cards, card.instanceId) {
        if (cards.isNotEmpty()) cards else listOf(card)
    }
    val safeInitial = remember(activeCards, initialIndex, card.instanceId) {
        val byId = activeCards.indexOfFirst { it.instanceId == card.instanceId }
        if (byId >= 0) byId else initialIndex.coerceIn(0, (activeCards.size - 1).coerceAtLeast(0))
    }
    val pagerState = rememberPagerState(initialPage = safeInitial) { activeCards.size }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(pagerState.currentPage, activeCards.size) {
        val current = activeCards.getOrNull(pagerState.currentPage)
        if (current != null) {
            onPageChanged(current)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.94f),
            shape = RoundedCornerShape(18.dp),
            color = ArenaSurfaceDark,
            border = BorderStroke(1.5.dp, ArenaGold.copy(alpha = 0.75f)),
            shadowElevation = 20.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HorizontalPager(
                    state = pagerState,
                    pageSpacing = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) { pageIndex ->
                    val pageCard = activeCards.getOrElse(pageIndex) { card }
                    val masked = isCardMasked?.invoke(pageCard) ?: maskIdentity
                    val headerManaSymbols = remember(pageCard.manaCost, masked) {
                        if (masked) emptyList() else parseManaSymbols(pageCard.manaCost)
                    }

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val artUri = if (masked) null else (pageCard.activeImageUri ?: pageCard.imageUri)
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .aspectRatio(0.714f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ArenaSurfaceHighDark)
                                .border(1.5.dp, ArenaGold.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (masked) {
                                ArenaCardBackView(
                                    sleeveId = LocalCardSleeveId.current,
                                    label = "Face-Down Card",
                                    subLabel = "Hidden Identity",
                                    cornerRadius = 12.dp,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else CardArtwork(artUri, pageCard.name) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = pageCard.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = pageCard.typeLine,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ArenaOnSurfaceVariantDark,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CardNameAndManaHeader(
                                    modifier = Modifier.weight(1f),
                                    horizontalGap = 10.dp,
                                    alignManaEnd = false,
                                    name = {
                                        Text(
                                            text = if (masked) "Face-Down Card" else pageCard.name,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White
                                        )
                                    },
                                    mana = {
                                        if (headerManaSymbols.isNotEmpty()) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                headerManaSymbols.forEach { symbol ->
                                                    ManaSymbolPip(symbol = symbol, size = 24.dp)
                                                }
                                            }
                                        }
                                    }
                                )

                                if (activeCards.size > 1) {
                                    ArenaInlinePagerControl(
                                        currentIndex = pagerState.currentPage,
                                        totalCount = activeCards.size,
                                        accentColor = ArenaGold,
                                        onSelectPage = { page ->
                                            coroutineScope.launch {
                                                pagerState.animateScrollToPage(page.coerceIn(0, activeCards.size - 1))
                                            }
                                        },
                                        modifier = Modifier.padding(horizontal = 8.dp)
                                    )
                                }

                                Button(
                                    onClick = onDismiss,
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Text("Close", fontWeight = FontWeight.Bold)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (masked) "Hidden Identity" else pageCard.typeLine,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ArenaCyan,
                                    modifier = Modifier.weight(1f)
                                )
                                pageCard.formattedPowerToughness()?.let { pt ->
                                    ArenaStatusPill(text = "P/T $pt", color = ArenaGold)
                                }
                            }

                            HorizontalDivider(color = ArenaOutlineVariantDark)

                            val oracleScrollState = rememberScrollState()
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ArenaSurfaceLowDark,
                                border = BorderStroke(1.dp, ArenaOutlineVariantDark),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScrollWithIndicator(oracleScrollState)
                                        .padding(14.dp)
                                ) {
                                    OracleTextWithInlineMana(
                                        oracleText = if (masked) {
                                            "This card is face-down. Its rules text is hidden."
                                        } else if (pageCard.oracleText.isNullOrBlank()) {
                                            "(No rules text)"
                                        } else {
                                            pageCard.oracleText
                                        },
                                        fontSize = 16.sp,
                                        lineHeight = 24.sp,
                                        textColor = Color(0xFFF8FAFC)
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
