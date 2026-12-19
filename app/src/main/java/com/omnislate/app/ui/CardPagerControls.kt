package com.omnislate.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnislate.app.ui.tabletop.CardInspectorSheet

/**
 * Reusable horizontal pager navigation bar with Prev/Next arrow buttons,
 * a position counter ("X / N"), swipe hint, and animated dot/pill page indicators.
 */
@Composable
fun ArenaCardPagerNavigationBar(
    currentIndex: Int,
    totalCount: Int,
    onSelectPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = Color(0xFF38BDF8),
    compact: Boolean = false
) {
    if (totalCount <= 1) return

    val view = LocalView.current
    val canPrev = currentIndex > 0
    val canNext = currentIndex < totalCount - 1

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF0F172A).copy(alpha = 0.78f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 3.dp else 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (canPrev) accentColor.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.04f),
                border = BorderStroke(
                    1.dp,
                    if (canPrev) accentColor.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.10f)
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = canPrev) {
                        if (canPrev) {
                            performArenaClickHaptic(view)
                            onSelectPage(currentIndex - 1)
                        }
                    }
            ) {
                Text(
                    text = "‹ Prev",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (canPrev) accentColor else Color(0xFF64748B),
                    modifier = Modifier.padding(horizontal = if (compact) 9.dp else 11.dp, vertical = if (compact) 3.dp else 4.dp)
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${currentIndex + 1} / $totalCount",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )

                // Sliding window of up to 7 dot indicators
                val maxDots = 7
                val halfWindow = maxDots / 2
                val startIdx = (currentIndex - halfWindow)
                    .coerceAtMost((totalCount - maxDots).coerceAtLeast(0))
                    .coerceAtLeast(0)
                val endIdx = (startIdx + maxDots - 1).coerceAtMost(totalCount - 1)

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (startIdx > 0) {
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.25f))
                        )
                    }
                    for (idx in startIdx..endIdx) {
                        val isSelected = idx == currentIndex
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(if (isSelected) 16.dp else 6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) accentColor
                                    else Color.White.copy(alpha = 0.28f)
                                )
                                .clickable {
                                    performArenaClickHaptic(view)
                                    onSelectPage(idx)
                                }
                        )
                    }
                    if (endIdx < totalCount - 1) {
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.25f))
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (canNext) accentColor.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.04f),
                border = BorderStroke(
                    1.dp,
                    if (canNext) accentColor.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.10f)
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = canNext) {
                        if (canNext) {
                            performArenaClickHaptic(view)
                            onSelectPage(currentIndex + 1)
                        }
                    }
            ) {
                Text(
                    text = "Next ›",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (canNext) accentColor else Color(0xFF64748B),
                    modifier = Modifier.padding(horizontal = if (compact) 9.dp else 11.dp, vertical = if (compact) 3.dp else 4.dp)
                )
            }
        }
    }
}

/**
 * Ultra-compact inline pager control designed to sit directly between the Zone tag
 * (e.g., "Hand") and the "Close ✕" button in the top row of CardInspectorSheet.
 */
@Composable
fun ArenaInlinePagerControl(
    currentIndex: Int,
    totalCount: Int,
    onSelectPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = Color(0xFF38BDF8)
) {
    if (totalCount <= 1) return
    val view = LocalView.current
    val canPrev = currentIndex > 0
    val canNext = currentIndex < totalCount - 1

    Surface(
        shape = RoundedCornerShape(50),
        color = Color(0xFF0F172A).copy(alpha = 0.85f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = if (canPrev) accentColor.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(enabled = canPrev) {
                        if (canPrev) {
                            performArenaClickHaptic(view)
                            onSelectPage(currentIndex - 1)
                        }
                    }
            ) {
                Text(
                    text = "‹",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (canPrev) accentColor else Color(0xFF64748B),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp)
                )
            }

            Text(
                text = "${currentIndex + 1}/$totalCount",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )

            val maxDots = 5
            val halfWindow = maxDots / 2
            val startIdx = (currentIndex - halfWindow)
                .coerceAtMost((totalCount - maxDots).coerceAtLeast(0))
                .coerceAtLeast(0)
            val endIdx = (startIdx + maxDots - 1).coerceAtMost(totalCount - 1)

            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (idx in startIdx..endIdx) {
                    val isSelected = idx == currentIndex
                    Box(
                        modifier = Modifier
                            .height(5.dp)
                            .width(if (isSelected) 12.dp else 5.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) accentColor
                                else Color.White.copy(alpha = 0.28f)
                            )
                            .clickable {
                                performArenaClickHaptic(view)
                                onSelectPage(idx)
                            }
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = if (canNext) accentColor.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(enabled = canNext) {
                        if (canNext) {
                            performArenaClickHaptic(view)
                            onSelectPage(currentIndex + 1)
                        }
                    }
            ) {
                Text(
                    text = "›",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (canNext) accentColor else Color(0xFF64748B),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp)
                )
            }
        }
    }
}
