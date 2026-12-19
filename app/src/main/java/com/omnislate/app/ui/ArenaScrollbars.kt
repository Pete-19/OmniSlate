package com.omnislate.app.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

fun Modifier.arenaVerticalScrollbar(
    state: ScrollState,
    thickness: Dp = 3.dp,
    edgePadding: Dp = 1.5.dp,
    thumbColor: Color = Color(0xFF38BDF8).copy(alpha = 0.68f),
    trackColor: Color = Color.White.copy(alpha = 0.10f)
): Modifier = this.drawWithContent {
    drawContent()
    val maxScroll = state.maxValue
    if (maxScroll <= 0 || size.height <= 0f) return@drawWithContent

    val thicknessPx = thickness.toPx()
    val edgePx = edgePadding.toPx()
    val marginPx = 2.dp.toPx()
    val viewportH = size.height
    val trackLen = (viewportH - marginPx * 2f).coerceAtLeast(8f)
    val minThumbPx = 20.dp.toPx().coerceAtMost(trackLen * 0.55f)
    val totalContentH = viewportH + maxScroll.toFloat()
    val thumbLen = (trackLen * (viewportH / totalContentH)).coerceIn(minThumbPx, trackLen)
    val progress = (state.value.toFloat() / maxScroll.toFloat()).coerceIn(0f, 1f)
    val thumbTop = marginPx + (trackLen - thumbLen) * progress
    val barX = (size.width - thicknessPx - edgePx).coerceAtLeast(0f)
    val radius = CornerRadius(thicknessPx / 2f, thicknessPx / 2f)

    drawRoundRect(
        color = trackColor,
        topLeft = Offset(barX, marginPx),
        size = Size(thicknessPx, trackLen),
        cornerRadius = radius
    )
    drawRoundRect(
        color = thumbColor,
        topLeft = Offset(barX, thumbTop),
        size = Size(thicknessPx, thumbLen),
        cornerRadius = radius
    )
}

fun Modifier.arenaHorizontalScrollbar(
    state: ScrollState,
    thickness: Dp = 3.dp,
    edgePadding: Dp = 1.5.dp,
    thumbColor: Color = Color(0xFF38BDF8).copy(alpha = 0.68f),
    trackColor: Color = Color.White.copy(alpha = 0.10f)
): Modifier = this.drawWithContent {
    drawContent()
    val maxScroll = state.maxValue
    if (maxScroll <= 0 || size.width <= 0f) return@drawWithContent

    val thicknessPx = thickness.toPx()
    val edgePx = edgePadding.toPx()
    val marginPx = 2.dp.toPx()
    val viewportW = size.width
    val trackLen = (viewportW - marginPx * 2f).coerceAtLeast(8f)
    val minThumbPx = 20.dp.toPx().coerceAtMost(trackLen * 0.55f)
    val totalContentW = viewportW + maxScroll.toFloat()
    val thumbLen = (trackLen * (viewportW / totalContentW)).coerceIn(minThumbPx, trackLen)
    val progress = (state.value.toFloat() / maxScroll.toFloat()).coerceIn(0f, 1f)
    val thumbLeft = marginPx + (trackLen - thumbLen) * progress
    val barY = (size.height - thicknessPx - edgePx).coerceAtLeast(0f)
    val radius = CornerRadius(thicknessPx / 2f, thicknessPx / 2f)

    drawRoundRect(
        color = trackColor,
        topLeft = Offset(marginPx, barY),
        size = Size(trackLen, thicknessPx),
        cornerRadius = radius
    )
    drawRoundRect(
        color = thumbColor,
        topLeft = Offset(thumbLeft, barY),
        size = Size(thumbLen, thicknessPx),
        cornerRadius = radius
    )
}

fun Modifier.verticalScrollWithIndicator(
    state: ScrollState,
    enabled: Boolean = true,
    thickness: Dp = 3.dp,
    thumbColor: Color = Color(0xFF38BDF8).copy(alpha = 0.68f)
): Modifier = this
    .arenaVerticalScrollbar(state = state, thickness = thickness, thumbColor = thumbColor)
    .verticalScroll(state = state, enabled = enabled)

fun Modifier.horizontalScrollWithIndicator(
    state: ScrollState,
    enabled: Boolean = true,
    thickness: Dp = 3.dp,
    thumbColor: Color = Color(0xFF38BDF8).copy(alpha = 0.68f)
): Modifier = this
    .arenaHorizontalScrollbar(state = state, thickness = thickness, thumbColor = thumbColor)
    .horizontalScroll(state = state, enabled = enabled)

fun Modifier.arenaLazyVerticalScrollbar(
    state: LazyListState,
    thickness: Dp = 3.dp,
    edgePadding: Dp = 1.5.dp,
    thumbColor: Color = Color(0xFF38BDF8).copy(alpha = 0.68f),
    trackColor: Color = Color.White.copy(alpha = 0.10f)
): Modifier = this.drawWithContent {
    drawContent()
    val layoutInfo = state.layoutInfo
    val visibleItems = layoutInfo.visibleItemsInfo
    val totalItems = layoutInfo.totalItemsCount
    if (totalItems <= 0 || visibleItems.isEmpty() || (!state.canScrollForward && !state.canScrollBackward)) {
        return@drawWithContent
    }

    val viewportH = size.height
    if (viewportH <= 0f) return@drawWithContent

    val avgItemSize = (visibleItems.sumOf { it.size }.toFloat() / visibleItems.size.coerceAtLeast(1))
        .coerceAtLeast(1f)
    val estimatedTotalH = (avgItemSize * totalItems).coerceAtLeast(viewportH + 1f)
    val first = visibleItems.first()
    val estimatedScrollY = (first.index * avgItemSize - first.offset).coerceAtLeast(0f)
    val maxScrollY = (estimatedTotalH - viewportH).coerceAtLeast(1f)
    val progress = if (!state.canScrollForward) {
        1f
    } else {
        (estimatedScrollY / maxScrollY).coerceIn(0f, 1f)
    }

    val thicknessPx = thickness.toPx()
    val edgePx = edgePadding.toPx()
    val marginPx = 2.dp.toPx()
    val trackLen = (viewportH - marginPx * 2f).coerceAtLeast(8f)
    val minThumbPx = 20.dp.toPx().coerceAtMost(trackLen * 0.55f)
    val thumbLen = (trackLen * (viewportH / estimatedTotalH)).coerceIn(minThumbPx, trackLen)
    val thumbTop = marginPx + (trackLen - thumbLen) * progress
    val barX = (size.width - thicknessPx - edgePx).coerceAtLeast(0f)
    val radius = CornerRadius(thicknessPx / 2f, thicknessPx / 2f)

    drawRoundRect(
        color = trackColor,
        topLeft = Offset(barX, marginPx),
        size = Size(thicknessPx, trackLen),
        cornerRadius = radius
    )
    drawRoundRect(
        color = thumbColor,
        topLeft = Offset(barX, thumbTop),
        size = Size(thicknessPx, thumbLen),
        cornerRadius = radius
    )
}

fun Modifier.arenaLazyGridVerticalScrollbar(
    state: LazyGridState,
    columns: Int,
    thickness: Dp = 3.dp,
    edgePadding: Dp = 1.5.dp,
    thumbColor: Color = Color(0xFF38BDF8).copy(alpha = 0.68f),
    trackColor: Color = Color.White.copy(alpha = 0.10f)
): Modifier = this.drawWithContent {
    drawContent()
    val layoutInfo = state.layoutInfo
    val visibleItems = layoutInfo.visibleItemsInfo
    val totalItems = layoutInfo.totalItemsCount
    if (totalItems <= 0 || visibleItems.isEmpty() || (!state.canScrollForward && !state.canScrollBackward)) {
        return@drawWithContent
    }

    val viewportH = size.height
    if (viewportH <= 0f) return@drawWithContent

    val safeCols = columns.coerceAtLeast(1)
    val totalRows = ((totalItems + safeCols - 1) / safeCols).coerceAtLeast(1)
    val avgRowHeight = (visibleItems.sumOf { it.size.height }.toFloat() / visibleItems.size.coerceAtLeast(1))
        .coerceAtLeast(1f)
    val estimatedTotalH = (avgRowHeight * totalRows).coerceAtLeast(viewportH + 1f)
    val first = visibleItems.first()
    val firstRow = first.index / safeCols
    val estimatedScrollY = (firstRow * avgRowHeight - first.offset.y).coerceAtLeast(0f)
    val maxScrollY = (estimatedTotalH - viewportH).coerceAtLeast(1f)
    val progress = if (!state.canScrollForward) {
        1f
    } else {
        (estimatedScrollY / maxScrollY).coerceIn(0f, 1f)
    }

    val thicknessPx = thickness.toPx()
    val edgePx = edgePadding.toPx()
    val marginPx = 2.dp.toPx()
    val trackLen = (viewportH - marginPx * 2f).coerceAtLeast(8f)
    val minThumbPx = 20.dp.toPx().coerceAtMost(trackLen * 0.55f)
    val thumbLen = (trackLen * (viewportH / estimatedTotalH)).coerceIn(minThumbPx, trackLen)
    val thumbTop = marginPx + (trackLen - thumbLen) * progress
    val barX = (size.width - thicknessPx - edgePx).coerceAtLeast(0f)
    val radius = CornerRadius(thicknessPx / 2f, thicknessPx / 2f)

    drawRoundRect(
        color = trackColor,
        topLeft = Offset(barX, marginPx),
        size = Size(thicknessPx, trackLen),
        cornerRadius = radius
    )
    drawRoundRect(
        color = thumbColor,
        topLeft = Offset(barX, thumbTop),
        size = Size(thicknessPx, thumbLen),
        cornerRadius = radius
    )
}

fun Modifier.arenaLazyHorizontalScrollbar(
    state: LazyListState,
    thickness: Dp = 3.dp,
    edgePadding: Dp = 1.5.dp,
    thumbColor: Color = Color(0xFF38BDF8).copy(alpha = 0.68f),
    trackColor: Color = Color.White.copy(alpha = 0.10f)
): Modifier = this.drawWithContent {
    drawContent()
    val layoutInfo = state.layoutInfo
    val visibleItems = layoutInfo.visibleItemsInfo
    val totalItems = layoutInfo.totalItemsCount
    if (totalItems <= 0 || visibleItems.isEmpty() || (!state.canScrollForward && !state.canScrollBackward)) {
        return@drawWithContent
    }

    val viewportW = size.width
    if (viewportW <= 0f) return@drawWithContent

    val avgItemSize = (visibleItems.sumOf { it.size }.toFloat() / visibleItems.size.coerceAtLeast(1))
        .coerceAtLeast(1f)
    val estimatedTotalW = (avgItemSize * totalItems).coerceAtLeast(viewportW + 1f)
    val first = visibleItems.first()
    val estimatedScrollX = (first.index * avgItemSize - first.offset).coerceAtLeast(0f)
    val maxScrollX = (estimatedTotalW - viewportW).coerceAtLeast(1f)
    val progress = if (!state.canScrollForward) {
        1f
    } else {
        (estimatedScrollX / maxScrollX).coerceIn(0f, 1f)
    }

    val thicknessPx = thickness.toPx()
    val edgePx = edgePadding.toPx()
    val marginPx = 2.dp.toPx()
    val trackLen = (viewportW - marginPx * 2f).coerceAtLeast(8f)
    val minThumbPx = 20.dp.toPx().coerceAtMost(trackLen * 0.55f)
    val thumbLen = (trackLen * (viewportW / estimatedTotalW)).coerceIn(minThumbPx, trackLen)
    val thumbLeft = marginPx + (trackLen - thumbLen) * progress
    val barY = (size.height - thicknessPx - edgePx).coerceAtLeast(0f)
    val radius = CornerRadius(thicknessPx / 2f, thicknessPx / 2f)

    drawRoundRect(
        color = trackColor,
        topLeft = Offset(marginPx, barY),
        size = Size(trackLen, thicknessPx),
        cornerRadius = radius
    )
    drawRoundRect(
        color = thumbColor,
        topLeft = Offset(thumbLeft, barY),
        size = Size(thumbLen, thicknessPx),
        cornerRadius = radius
    )
}
