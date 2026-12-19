package com.omnislate.app.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

enum class TapRippleStyle(val displayName: String) {
    GLOW_RING("Glow Ring"),
    DOUBLE_WAVE("Double Wave"),
    SPARK_BURST("Spark Burst"),
    RUNIC_DIAMOND("Arcane Diamond"),
    HEX_PULSE("Hex Pulse"),
    SOFT_BLOOM("Soft Bloom");

    companion object {
        fun fromStoredName(raw: String?): TapRippleStyle {
            if (raw.isNullOrBlank()) return GLOW_RING
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: GLOW_RING
        }
    }
}

object ArenaHapticConfig {
    @Volatile
    var enabled: Boolean = true

    @Volatile
    var strength: Float = 0.65f
}

private fun resolveSystemVibrator(context: Context?): Vibrator? {
    if (context == null) return null
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vm?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
}

fun performArenaClickHaptic(view: View, strengthOverride: Float? = null) {
    if (strengthOverride == null && !ArenaHapticConfig.enabled) return
    val clampedStrength = (strengthOverride ?: ArenaHapticConfig.strength).coerceIn(0.15f, 1.0f)

    var vibratedDirectly = false
    runCatching {
        val vibrator = resolveSystemVibrator(view.context)
        if (vibrator?.hasVibrator() == true) {
            if (vibrator.hasAmplitudeControl()) {
                val durationMs = (8L + (14f * clampedStrength).roundToInt().toLong()).coerceIn(8L, 24L)
                val amplitude = (28 + (227f * clampedStrength).roundToInt()).coerceIn(28, 255)
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
                vibratedDirectly = true
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val effectId = when {
                    clampedStrength < 0.40f -> VibrationEffect.EFFECT_TICK
                    clampedStrength < 0.78f -> VibrationEffect.EFFECT_CLICK
                    else -> VibrationEffect.EFFECT_HEAVY_CLICK
                }
                vibrator.vibrate(VibrationEffect.createPredefined(effectId))
                vibratedDirectly = true
            } else {
                val durationMs = (8L + (18f * clampedStrength).roundToInt().toLong()).coerceIn(8L, 26L)
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
                vibratedDirectly = true
            }
        }
    }
    if (!vibratedDirectly) {
        runCatching {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
    }
}

/**
 * Crisp subtle double-pulse haptic nudge used for incoming in-game chat popups.
 */
fun performArenaNotificationHaptic(view: View) {
    if (!ArenaHapticConfig.enabled) return
    val clampedStrength = ArenaHapticConfig.strength.coerceIn(0.15f, 1.0f)
    var vibratedDirectly = false
    runCatching {
        val vibrator = resolveSystemVibrator(view.context)
        if (vibrator?.hasVibrator() == true) {
            val pulse1 = (12L + (10f * clampedStrength).roundToInt().toLong()).coerceIn(12L, 22L)
            val pulse2 = (16L + (12f * clampedStrength).roundToInt().toLong()).coerceIn(16L, 28L)
            val timings = longArrayOf(0L, pulse1, 52L, pulse2)
            if (vibrator.hasAmplitudeControl()) {
                val amp1 = (45 + (165f * clampedStrength).roundToInt()).coerceIn(45, 210)
                val amp2 = (60 + (195f * clampedStrength).roundToInt()).coerceIn(60, 255)
                vibrator.vibrate(VibrationEffect.createWaveform(timings, intArrayOf(0, amp1, 0, amp2), -1))
                vibratedDirectly = true
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK))
                vibratedDirectly = true
            } else {
                vibrator.vibrate(VibrationEffect.createWaveform(timings, -1))
                vibratedDirectly = true
            }
        }
    }
    if (!vibratedDirectly) {
        runCatching {
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
    }
}

private class TapFlashBurst(
    val position: Offset,
    val style: TapRippleStyle,
    val progress: Animatable<Float, *> = Animatable(0f)
)

private fun DrawScope.drawTapRippleBurst(
    position: Offset,
    progress: Float,
    style: TapRippleStyle,
    intensity: Float,
    primaryColor: Color,
    secondaryColor: Color
) {
    val clampedIntensity = intensity.coerceIn(0.20f, 1.50f)
    val fade = (1f - progress).coerceIn(0f, 1f)
    fun scaledAlpha(base: Float): Float = (base * fade * clampedIntensity).coerceIn(0f, 1f)
    val scaleBoost = 0.86f + (0.20f * clampedIntensity)

    when (style) {
        TapRippleStyle.GLOW_RING -> {
            val maxRadius = 26.dp.toPx() * scaleBoost
            val currentRadius = 7.dp.toPx() + (maxRadius - 7.dp.toPx()) * progress
            drawCircle(
                color = secondaryColor.copy(alpha = scaledAlpha(0.30f)),
                radius = currentRadius,
                center = position
            )
            drawCircle(
                color = Color.White.copy(alpha = scaledAlpha(0.75f)),
                radius = currentRadius,
                center = position,
                style = Stroke(width = (1.8.dp.toPx() * (0.8f + 0.25f * clampedIntensity)))
            )
        }

        TapRippleStyle.DOUBLE_WAVE -> {
            val outerMax = 30.dp.toPx() * scaleBoost
            val outerR = 6.dp.toPx() + (outerMax - 6.dp.toPx()) * progress
            val innerProgress = ((progress - 0.16f) / 0.84f).coerceIn(0f, 1f)
            val innerR = 4.dp.toPx() + (outerMax * 0.68f - 4.dp.toPx()) * innerProgress
            drawCircle(
                color = primaryColor.copy(alpha = scaledAlpha(0.70f)),
                radius = outerR,
                center = position,
                style = Stroke(width = 1.9.dp.toPx())
            )
            if (innerProgress > 0f) {
                val innerFade = (1f - innerProgress).coerceIn(0f, 1f)
                drawCircle(
                    color = secondaryColor.copy(alpha = (0.78f * innerFade * clampedIntensity).coerceIn(0f, 1f)),
                    radius = innerR,
                    center = position,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        }

        TapRippleStyle.SPARK_BURST -> {
            val innerR = (4.dp.toPx() + 14.dp.toPx() * progress) * scaleBoost
            val outerR = (10.dp.toPx() + 22.dp.toPx() * progress) * scaleBoost
            drawCircle(
                color = primaryColor.copy(alpha = scaledAlpha(0.42f)),
                radius = (9.dp.toPx() * (1f - progress * 0.55f)).coerceAtLeast(1f),
                center = position
            )
            val sparkCount = 8
            for (i in 0 until sparkCount) {
                val angle = (i * (2.0 * PI / sparkCount)) + (progress * 0.22)
                val cosA = cos(angle).toFloat()
                val sinA = sin(angle).toFloat()
                val start = Offset(position.x + cosA * innerR, position.y + sinA * innerR)
                val end = Offset(position.x + cosA * outerR, position.y + sinA * outerR)
                drawLine(
                    color = if (i % 2 == 0) {
                        primaryColor.copy(alpha = scaledAlpha(0.90f))
                    } else {
                        Color.White.copy(alpha = scaledAlpha(0.80f))
                    },
                    start = start,
                    end = end,
                    strokeWidth = (2.1.dp.toPx() * (1f - progress * 0.45f)).coerceAtLeast(1f),
                    cap = StrokeCap.Round
                )
            }
        }

        TapRippleStyle.RUNIC_DIAMOND -> {
            val maxR = 26.dp.toPx() * scaleBoost
            val r = 6.dp.toPx() + (maxR - 6.dp.toPx()) * progress
            val rot = progress * 0.55f
            val diamond = Path()
            for (k in 0 until 4) {
                val a = k * (PI / 2.0) + rot
                val px = position.x + (cos(a) * r).toFloat()
                val py = position.y + (sin(a) * r).toFloat()
                if (k == 0) diamond.moveTo(px, py) else diamond.lineTo(px, py)
            }
            diamond.close()
            drawPath(
                path = diamond,
                color = primaryColor.copy(alpha = scaledAlpha(0.24f))
            )
            drawPath(
                path = diamond,
                color = primaryColor.copy(alpha = scaledAlpha(0.85f)),
                style = Stroke(width = 1.8.dp.toPx(), join = StrokeJoin.Miter)
            )
            drawCircle(
                color = Color.White.copy(alpha = scaledAlpha(0.65f)),
                radius = r * 0.48f,
                center = position,
                style = Stroke(width = 1.2.dp.toPx())
            )
        }

        TapRippleStyle.HEX_PULSE -> {
            val maxR = 27.dp.toPx() * scaleBoost
            val r = 7.dp.toPx() + (maxR - 7.dp.toPx()) * progress
            val hex = Path()
            for (k in 0 until 6) {
                val a = k * (PI / 3.0) + (PI / 6.0)
                val px = position.x + (cos(a) * r).toFloat()
                val py = position.y + (sin(a) * r).toFloat()
                if (k == 0) hex.moveTo(px, py) else hex.lineTo(px, py)
            }
            hex.close()
            drawPath(
                path = hex,
                color = secondaryColor.copy(alpha = scaledAlpha(0.24f))
            )
            drawPath(
                path = hex,
                color = secondaryColor.copy(alpha = scaledAlpha(0.85f)),
                style = Stroke(width = 1.8.dp.toPx(), join = StrokeJoin.Round)
            )
        }

        TapRippleStyle.SOFT_BLOOM -> {
            val maxR = 34.dp.toPx() * scaleBoost
            val r = (10.dp.toPx() + (maxR - 10.dp.toPx()) * progress).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = scaledAlpha(0.55f)),
                        secondaryColor.copy(alpha = scaledAlpha(0.28f)),
                        Color.Transparent
                    ),
                    center = position,
                    radius = r
                ),
                radius = r,
                center = position
            )
        }
    }
}

/**
 * Root wrapper that renders a configurable visual ripple burst and triggers haptic feedback
 * on every quick tap gesture anywhere in the app so button taps always feel responsive.
 */
@Composable
fun ArenaGlobalTouchFeedbackWrapper(
    modifier: Modifier = Modifier,
    enableHapticFeedback: Boolean = true,
    hapticStrength: Float = 0.65f,
    enableVisualTapFlash: Boolean = true,
    tapRippleIntensity: Float = 0.75f,
    tapRippleStyle: TapRippleStyle = TapRippleStyle.GLOW_RING,
    content: @Composable BoxScope.() -> Unit
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val activeBursts = remember { mutableStateListOf<TapFlashBurst>() }
    val latestHapticEnabled by androidx.compose.runtime.rememberUpdatedState(enableHapticFeedback)
    val latestHapticStrength by androidx.compose.runtime.rememberUpdatedState(hapticStrength)
    val latestFlashEnabled by androidx.compose.runtime.rememberUpdatedState(enableVisualTapFlash)
    val latestRippleIntensity by androidx.compose.runtime.rememberUpdatedState(tapRippleIntensity)
    val latestRippleStyle by androidx.compose.runtime.rememberUpdatedState(tapRippleStyle)

    SideEffect {
        ArenaHapticConfig.enabled = enableHapticFeedback
        ArenaHapticConfig.strength = hapticStrength.coerceIn(0.15f, 1.0f)
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    var downPos: Offset? = null
                    var downTime = 0L
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull() ?: continue
                        if (change.pressed && !change.previousPressed) {
                            downPos = change.position
                            downTime = System.currentTimeMillis()
                        } else if (!change.pressed && change.previousPressed) {
                            val start = downPos
                            val elapsed = System.currentTimeMillis() - downTime
                            downPos = null
                            if (start != null && elapsed <= 320L) {
                                val dist = hypot(
                                    change.position.x - start.x,
                                    change.position.y - start.y
                                )
                                if (dist <= 28.dp.toPx()) {
                                    if (latestHapticEnabled) {
                                        performArenaClickHaptic(view, strengthOverride = latestHapticStrength)
                                    }
                                    if (latestFlashEnabled) {
                                        val burst = TapFlashBurst(
                                            position = change.position,
                                            style = latestRippleStyle
                                        )
                                        activeBursts.add(burst)
                                        scope.launch {
                                            burst.progress.animateTo(
                                                targetValue = 1f,
                                                animationSpec = tween(durationMillis = 270)
                                            )
                                            activeBursts.remove(burst)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
    ) {
        content()

        if (activeBursts.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                for (burst in activeBursts) {
                    drawTapRippleBurst(
                        position = burst.position,
                        progress = burst.progress.value,
                        style = burst.style,
                        intensity = latestRippleIntensity,
                        primaryColor = primaryColor,
                        secondaryColor = secondaryColor
                    )
                }
            }
        }
    }
}

/**
 * Interactive preview pad for Settings so users can immediately see and feel their
 * chosen tap ripple style, ripple intensity, and haptic strength.
 */
@Composable
fun ArenaTouchFeedbackPreviewPad(
    enableHapticFeedback: Boolean,
    hapticStrength: Float,
    enableVisualTapFlash: Boolean,
    tapRippleIntensity: Float,
    tapRippleStyle: TapRippleStyle,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val bursts = remember { mutableStateListOf<TapFlashBurst>() }
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val latestHapticEnabled by androidx.compose.runtime.rememberUpdatedState(enableHapticFeedback)
    val latestHapticStrength by androidx.compose.runtime.rememberUpdatedState(hapticStrength)
    val latestFlashEnabled by androidx.compose.runtime.rememberUpdatedState(enableVisualTapFlash)
    val latestRippleIntensity by androidx.compose.runtime.rememberUpdatedState(tapRippleIntensity)
    val latestRippleStyle by androidx.compose.runtime.rememberUpdatedState(tapRippleStyle)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(12.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: continue
                            if (change.pressed && !change.previousPressed) {
                                if (latestHapticEnabled) {
                                    performArenaClickHaptic(view, strengthOverride = latestHapticStrength)
                                }
                                if (latestFlashEnabled) {
                                    val burst = TapFlashBurst(
                                        position = change.position,
                                        style = latestRippleStyle
                                    )
                                    bursts.add(burst)
                                    scope.launch {
                                        burst.progress.animateTo(
                                            targetValue = 1f,
                                            animationSpec = tween(durationMillis = 270)
                                        )
                                        bursts.remove(burst)
                                    }
                                }
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Tap here to test ${tapRippleStyle.displayName} & haptics",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
            if (bursts.isNotEmpty()) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    for (burst in bursts) {
                        drawTapRippleBurst(
                            position = burst.position,
                            progress = burst.progress.value,
                            style = burst.style,
                            intensity = latestRippleIntensity,
                            primaryColor = primaryColor,
                            secondaryColor = secondaryColor
                        )
                    }
                }
            }
        }
    }
}
