package com.omnislate.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

enum class AppLoadingKind {
    DECK,
    MATCH
}

data class AppLoadingState(
    val kind: AppLoadingKind,
    val title: String,
    val subtitle: String? = null,
    val blocksInput: Boolean = true
)

/**
 * Custom OmniSlate animated loader featuring dual counter-rotating orbital arcs
 * around a softly breathing 3-card fanned silhouette.
 */
@Composable
fun ArenaCardOrbitLoader(
    kind: AppLoadingKind = AppLoadingKind.DECK,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val cardSurface = MaterialTheme.colorScheme.surfaceContainerHighest

    val infiniteTransition = rememberInfiniteTransition(label = "ArenaCardOrbitLoader")
    val outerAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (kind == AppLoadingKind.MATCH) 1350 else 1700, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "OuterRingAngle"
    )
    val innerAngle by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (kind == AppLoadingKind.MATCH) 1900 else 2300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "InnerRingAngle"
    )
    val fanPulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "CardFanPulse"
    )

    Canvas(modifier = modifier.size(size)) {
        val diameter = this.size.minDimension
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val outerStroke = (diameter * 0.055f).coerceAtLeast(2.2f)
        val innerStroke = (diameter * 0.042f).coerceAtLeast(1.8f)

        // Subtle ambient core glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryColor.copy(alpha = 0.22f + 0.12f * fanPulse),
                    secondaryColor.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = center,
                radius = diameter * 0.48f
            ),
            radius = diameter * 0.48f,
            center = center
        )

        // Faint static guide ring
        drawCircle(
            color = primaryColor.copy(alpha = 0.15f),
            radius = diameter * 0.45f,
            center = center,
            style = Stroke(width = outerStroke * 0.7f)
        )

        // Outer rotating arc (primary)
        val outerInset = outerStroke
        val outerArcSize = Size(diameter - outerInset * 2f, diameter - outerInset * 2f)
        drawArc(
            color = primaryColor,
            startAngle = outerAngle,
            sweepAngle = 115f,
            useCenter = false,
            topLeft = Offset(outerInset, outerInset),
            size = outerArcSize,
            style = Stroke(width = outerStroke, cap = StrokeCap.Round)
        )
        drawArc(
            color = primaryColor.copy(alpha = 0.35f),
            startAngle = outerAngle + 180f,
            sweepAngle = 60f,
            useCenter = false,
            topLeft = Offset(outerInset, outerInset),
            size = outerArcSize,
            style = Stroke(width = outerStroke * 0.85f, cap = StrokeCap.Round)
        )

        // Inner counter-rotating arc (secondary)
        val innerInset = diameter * 0.135f
        val innerArcSize = Size(diameter - innerInset * 2f, diameter - innerInset * 2f)
        drawArc(
            color = secondaryColor.copy(alpha = 0.9f),
            startAngle = innerAngle,
            sweepAngle = 95f,
            useCenter = false,
            topLeft = Offset(innerInset, innerInset),
            size = innerArcSize,
            style = Stroke(width = innerStroke, cap = StrokeCap.Round)
        )

        // Animated 3-card fan in the center
        val cardWidth = diameter * 0.24f
        val cardHeight = cardWidth / 0.714f
        val cardCorner = CornerRadius(diameter * 0.045f, diameter * 0.045f)
        val cardTopLeft = Offset(center.x - cardWidth / 2f, center.y - cardHeight / 2f)
        val fanSpreadDeg = 11f + (10f * fanPulse)
        val cardBorder = (diameter * 0.025f).coerceAtLeast(1.2f)

        // Left fanned card
        rotate(degrees = -fanSpreadDeg, pivot = Offset(center.x, center.y + cardHeight * 0.35f)) {
            drawRoundRect(
                color = cardSurface,
                topLeft = cardTopLeft,
                size = Size(cardWidth, cardHeight),
                cornerRadius = cardCorner
            )
            drawRoundRect(
                color = secondaryColor.copy(alpha = 0.7f),
                topLeft = cardTopLeft,
                size = Size(cardWidth, cardHeight),
                cornerRadius = cardCorner,
                style = Stroke(width = cardBorder)
            )
        }

        // Right fanned card
        rotate(degrees = fanSpreadDeg, pivot = Offset(center.x, center.y + cardHeight * 0.35f)) {
            drawRoundRect(
                color = cardSurface,
                topLeft = cardTopLeft,
                size = Size(cardWidth, cardHeight),
                cornerRadius = cardCorner
            )
            drawRoundRect(
                color = secondaryColor.copy(alpha = 0.7f),
                topLeft = cardTopLeft,
                size = Size(cardWidth, cardHeight),
                cornerRadius = cardCorner,
                style = Stroke(width = cardBorder)
            )
        }

        // Center hero card (slightly elevated on pulse)
        val centerLift = -diameter * 0.035f * fanPulse
        val heroTopLeft = Offset(cardTopLeft.x, cardTopLeft.y + centerLift)
        drawRoundRect(
            color = cardSurface,
            topLeft = heroTopLeft,
            size = Size(cardWidth, cardHeight),
            cornerRadius = cardCorner
        )
        drawRoundRect(
            color = primaryColor,
            topLeft = heroTopLeft,
            size = Size(cardWidth, cardHeight),
            cornerRadius = cardCorner,
            style = Stroke(width = cardBorder * 1.25f)
        )
        // Small inner emblem pip on center card
        drawCircle(
            color = primaryColor.copy(alpha = 0.65f + 0.35f * fanPulse),
            radius = cardWidth * 0.18f,
            center = Offset(center.x, center.y + centerLift)
        )
    }
}

/**
 * Global animated loading overlay for deck parsing/importing and match initialization/resumption.
 * Applies a brief display debounce (~100 ms) so instant operations never flicker, while immediately
 * blocking duplicate input while active.
 */
@Composable
fun ArenaLoadingOverlay(
    loadingState: AppLoadingState?,
    modifier: Modifier = Modifier
) {
    var visibleCardState by remember { mutableStateOf<AppLoadingState?>(null) }

    LaunchedEffect(loadingState) {
        if (loadingState == null) {
            visibleCardState = null
        } else if (visibleCardState != null) {
            // Already visible — update text immediately without re-debouncing
            visibleCardState = loadingState
        } else {
            delay(100L)
            visibleCardState = loadingState
        }
    }

    val blocksNow = loadingState?.blocksInput == true
    val cardState = visibleCardState

    Box(modifier = modifier) {
        // Immediate input guard while loading is active to prevent duplicate taps
        if (blocksNow && cardState == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            )
        }

        AnimatedVisibility(
            visible = cardState != null,
            enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.94f, animationSpec = tween(170)),
            exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.96f, animationSpec = tween(160)),
            modifier = Modifier.fillMaxSize()
        ) {
            val shown = cardState ?: return@AnimatedVisibility
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.56f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        1.5.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    ),
                    shadowElevation = 18.dp,
                    modifier = Modifier
                        .padding(horizontal = 24.dp)
                        .widthIn(min = 240.dp, max = 330.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ArenaCardOrbitLoader(
                            kind = shown.kind,
                            size = 64.dp
                        )

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = shown.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!shown.subtitle.isNullOrBlank()) {
                                Text(
                                    text = shown.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth(0.72f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                    }
                }
            }
        }
    }
}
