package com.omnislate.app.ui.tabletop

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.omnislate.app.game.model.TargetingArrow
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
internal fun TargetingArrowsCanvasOverlay(
    arrows: List<TargetingArrow>,
    targetBoundsInRoot: Map<String, Rect>,
    visibleCardIds: Set<String>,
    cardControllerById: Map<String, String>,
    activeDragSourceId: String?,
    activeDragEndOffset: Offset?,
    activeDragColor: Color,
    modifier: Modifier = Modifier
) {
    fun resolveEndpointRect(endpointId: String): Rect? {
        if (endpointId.startsWith("PLAYER_")) {
            return targetBoundsInRoot[endpointId]
        }
        if (endpointId in visibleCardIds) {
            return targetBoundsInRoot[endpointId]
        }
        // Fallback: card belongs to a currently non-focused opponent — anchor arrow to their Pod Switcher pill
        val controllerId = cardControllerById[endpointId] ?: return null
        return targetBoundsInRoot["PLAYER_$controllerId"]
    }

    Canvas(modifier = modifier) {
        for (arrow in arrows) {
            val startRect = resolveEndpointRect(arrow.sourceCardId) ?: continue
            val endRect = resolveEndpointRect(arrow.targetId) ?: continue
            drawCurvedTargetingArrow(
                start = startRect.center,
                end = endRect.center,
                color = Color(arrow.colorHex)
            )
        }

        if (activeDragSourceId != null && activeDragEndOffset != null) {
            val startRect = resolveEndpointRect(activeDragSourceId)
            if (startRect != null) {
                drawCurvedTargetingArrow(
                    start = startRect.center,
                    end = activeDragEndOffset,
                    color = activeDragColor
                )
            }
        }
    }
}

private fun DrawScope.drawCurvedTargetingArrow(
    start: Offset,
    end: Offset,
    color: Color
) {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val dist = hypot(dx, dy)
    if (dist < 12f) return

    val midX = (start.x + end.x) * 0.5f
    val midY = (start.y + end.y) * 0.5f
    val normalX = -dy / dist
    val normalY = dx / dist
    val curveLift = (dist * 0.15f).coerceIn(16f, 60f)
    val control = Offset(midX + normalX * curveLift, midY + normalY * curveLift)

    val path = Path().apply {
        moveTo(start.x, start.y)
        quadraticTo(control.x, control.y, end.x, end.y)
    }

    drawPath(
        path = path,
        color = Color.Black.copy(alpha = 0.70f),
        style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
    )
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
    )

    drawCircle(
        color = color,
        radius = 4.5.dp.toPx(),
        center = start
    )

    val tangentAngle = atan2(end.y - control.y, end.x - control.x)
    val headLength = 14.dp.toPx()
    val headSpreadRad = Math.toRadians(27.0).toFloat()

    val wing1 = Offset(
        x = end.x - headLength * cos(tangentAngle - headSpreadRad),
        y = end.y - headLength * sin(tangentAngle - headSpreadRad)
    )
    val wing2 = Offset(
        x = end.x - headLength * cos(tangentAngle + headSpreadRad),
        y = end.y - headLength * sin(tangentAngle + headSpreadRad)
    )

    val headPath = Path().apply {
        moveTo(end.x, end.y)
        lineTo(wing1.x, wing1.y)
        lineTo(wing2.x, wing2.y)
        close()
    }
    drawPath(path = headPath, color = Color.Black.copy(alpha = 0.7f), style = Stroke(width = 3.dp.toPx()))
    drawPath(path = headPath, color = color)
}
