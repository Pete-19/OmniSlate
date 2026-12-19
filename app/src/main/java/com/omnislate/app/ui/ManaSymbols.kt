package com.omnislate.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val MANA_SYMBOL_REGEX = Regex("""\{([^}]+)\}""")

fun parseManaSymbols(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    return MANA_SYMBOL_REGEX.findAll(raw)
        .map { it.groupValues[1].trim().uppercase() }
        .filter { it.isNotEmpty() }
        .toList()
}

fun manaPipColors(part: String): Pair<Color, Color> {
    return when (part.trim().uppercase()) {
        "W" -> Color(0xFFF9FAF4) to Color(0xFF1C1917)
        "U" -> Color(0xFF0E68AB) to Color(0xFFFFFFFF)
        "B" -> Color(0xFF2B2523) to Color(0xFFE7E5E4)
        "R" -> Color(0xFFD3202A) to Color(0xFFFFFFFF)
        "G" -> Color(0xFF00733E) to Color(0xFFFFFFFF)
        "C" -> Color(0xFFBEB9B2) to Color(0xFF1C1917)
        "Q" -> Color(0xFF1E293B) to Color(0xFFF8FAFC)
        "E" -> Color(0xFF1E3A5F) to Color(0xFF38BDF8)
        else -> Color(0xFFCAC5C0) to Color(0xFF1C1917)
    }
}

/**
 * Responsive card title + mana cost header that displays the name on the left and mana cost
 * on the right on a single line whenever both fit comfortably, and automatically stacks the
 * mana cost onto a second row below the name when either is too long (e.g., Progenitus
 * `{W}{W}{U}{U}{B}{B}{R}{R}{G}{G}`), preventing the card name from ever being crushed or cut off.
 */
@Composable
fun CardNameAndManaHeader(
    name: @Composable () -> Unit,
    mana: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    horizontalGap: Dp = 8.dp,
    verticalGap: Dp = 3.dp,
    minNameWidth: Dp = 96.dp,
    alignManaEnd: Boolean = true
) {
    Layout(
        content = {
            Box { name() }
            Box { mana() }
        },
        modifier = modifier
    ) { measurables, constraints ->
        val nameMeasurable = measurables[0]
        val manaMeasurable = measurables[1]
        val maxW = constraints.maxWidth
        val gapPx = horizontalGap.roundToPx()
        val vGapPx = verticalGap.roundToPx()

        val childBaseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val manaPlaceable = manaMeasurable.measure(childBaseConstraints)

        if (manaPlaceable.width == 0) {
            val namePlaceable = nameMeasurable.measure(childBaseConstraints)
            val width = if (maxW == Constraints.Infinity) namePlaceable.width else maxW
            return@Layout layout(width.coerceAtLeast(constraints.minWidth), namePlaceable.height) {
                namePlaceable.placeRelative(0, 0)
            }
        }

        if (maxW == Constraints.Infinity) {
            val namePlaceable = nameMeasurable.measure(childBaseConstraints)
            val totalW = namePlaceable.width + gapPx + manaPlaceable.width
            val rowH = maxOf(namePlaceable.height, manaPlaceable.height)
            return@Layout layout(totalW, rowH) {
                namePlaceable.placeRelative(0, (rowH - namePlaceable.height) / 2)
                manaPlaceable.placeRelative(namePlaceable.width + gapPx, (rowH - manaPlaceable.height) / 2)
            }
        }

        val availableForName = (maxW - manaPlaceable.width - gapPx).coerceAtLeast(0)
        val nameNaturalW = nameMeasurable.maxIntrinsicWidth(constraints.maxHeight)
        val manaNaturalW = manaMeasurable.maxIntrinsicWidth(constraints.maxHeight)
        val manaWrapped = manaNaturalW > maxW
        val minSideBySideNamePx = minOf(maxW, maxOf(minNameWidth.roundToPx(), (maxW * 0.45f).toInt()))
        val fitsNaturally = !manaWrapped && nameNaturalW <= availableForName
        val fitsComfortably = !manaWrapped &&
            availableForName >= minSideBySideNamePx &&
            manaPlaceable.width <= (maxW * 0.55f).toInt()
        val singleRow = fitsNaturally || fitsComfortably

        if (singleRow) {
            val namePlaceable = nameMeasurable.measure(
                childBaseConstraints.copy(maxWidth = availableForName)
            )
            val rowH = maxOf(namePlaceable.height, manaPlaceable.height)
            val layoutW = maxW.coerceAtLeast(constraints.minWidth)
            layout(layoutW, rowH) {
                namePlaceable.placeRelative(0, (rowH - namePlaceable.height) / 2)
                val manaX = if (alignManaEnd) {
                    (layoutW - manaPlaceable.width).coerceAtLeast(namePlaceable.width + gapPx)
                } else {
                    namePlaceable.width + gapPx
                }
                manaPlaceable.placeRelative(manaX, (rowH - manaPlaceable.height) / 2)
            }
        } else {
            val namePlaceable = nameMeasurable.measure(
                childBaseConstraints.copy(maxWidth = maxW)
            )
            val totalH = namePlaceable.height + vGapPx + manaPlaceable.height
            val layoutW = maxW.coerceAtLeast(constraints.minWidth)
            layout(layoutW, totalH) {
                namePlaceable.placeRelative(0, 0)
                manaPlaceable.placeRelative(0, namePlaceable.height + vGapPx)
            }
        }
    }
}

/**
 * Reusable Row / FlowRow of MTG mana symbols parsed from a raw manaCost string like `"{2}{G}{W}{U}{B}"`.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManaCostPipsRow(
    manaCost: String?,
    modifier: Modifier = Modifier,
    pipSize: Dp = 18.dp,
    spacing: Dp = 3.dp
) {
    val symbols = remember(manaCost) { parseManaSymbols(manaCost) }
    if (symbols.isEmpty()) return

    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalArrangement = Arrangement.spacedBy(spacing)
    ) {
        symbols.forEach { sym ->
            ManaSymbolPip(symbol = sym, size = pipSize)
        }
    }
}

/**
 * Reusable circular MTG mana / symbol badge (`W`, `U`, `B`, `R`, `G`, `C`, `1`, `2`, `X`, `T`, `Q`, `E`, `S`, `G/U`, `W/P`, etc.).
 * Draws custom vector artwork for WUBRG, Colorless, Tap (`T`), Untap (`Q`), Energy (`E`), Snow (`S`), and Phyrexian (`P`).
 */
@Composable
fun ManaSymbolPip(
    symbol: String,
    size: Dp = 22.dp,
    modifier: Modifier = Modifier
) {
    val clean = symbol.trim().uppercase()
    val isHybrid = clean.contains("/")

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (isHybrid) {
            val parts = clean.split("/", limit = 2)
            val part1 = parts[0]
            val part2 = parts.getOrElse(1) { parts[0] }
            val isPhyrexian = part2 == "P" || part1 == "P"
            val primaryColorPart = if (part1 == "P") part2 else part1
            val (bg1, fg1) = manaPipColors(part1)
            val (bg2, _) = if (isPhyrexian) manaPipColors(primaryColorPart) else manaPipColors(part2)

            Canvas(modifier = Modifier.fillMaxSize()) {
                if (isPhyrexian) {
                    drawCircle(color = bg2)
                    val (_, phyText) = manaPipColors(primaryColorPart)
                    drawPhyrexianGlyph(color = phyText)
                } else {
                    drawArc(
                        color = bg1,
                        startAngle = 135f,
                        sweepAngle = 180f,
                        useCenter = true
                    )
                    drawArc(
                        color = bg2,
                        startAngle = 315f,
                        sweepAngle = 180f,
                        useCenter = true
                    )
                }
                drawCircle(
                    color = Color(0xFF0F172A),
                    style = Stroke(width = 1.4.dp.toPx())
                )
                drawCircle(
                    color = Color(0x55FFFFFF),
                    radius = (this.size.minDimension / 2f) - 1.4.dp.toPx(),
                    style = Stroke(width = 0.7.dp.toPx())
                )
            }

            if (!isPhyrexian) {
                Text(
                    text = clean,
                    fontSize = (size.value * 0.34f).sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (part1 == "W" && part2 == "W") fg1 else Color.White,
                    style = TextStyle(
                        shadow = Shadow(
                            color = Color.Black,
                            offset = Offset(1f, 1f),
                            blurRadius = 2f
                        )
                    ),
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            val (bgColor, glyphColor) = manaPipColors(clean)
            val outerRingColor = if (clean == "B" || clean == "Q") Color(0xFF78716C) else Color(0xFF0F172A)

            val hasCustomVectorGlyph = clean in setOf("W", "U", "B", "R", "G", "C", "T", "Q", "E", "S", "P")

            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(color = bgColor)
                // Subtle top-left specular highlight for authentic MTG pip depth
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (clean == "B" || clean == "Q") 0.14f else 0.24f),
                            Color.Transparent
                        ),
                        center = Offset(this.size.width * 0.34f, this.size.height * 0.30f),
                        radius = this.size.minDimension * 0.55f
                    )
                )
                drawCircle(
                    color = outerRingColor,
                    style = Stroke(width = 1.4.dp.toPx())
                )

                when (clean) {
                    "W" -> drawWhiteSunGlyph(glyphColor)
                    "U" -> drawBlueDropletGlyph(glyphColor)
                    "B" -> drawBlackSkullGlyph(glyphColor)
                    "R" -> drawRedFlameGlyph(glyphColor)
                    "G" -> drawGreenTreeGlyph(glyphColor)
                    "C" -> drawColorlessDiamondGlyph(glyphColor)
                    "T" -> drawTapArrowGlyph(glyphColor)
                    "Q" -> drawUntapArrowGlyph(glyphColor)
                    "E" -> drawEnergyBoltGlyph(glyphColor)
                    "S" -> drawSnowflakeGlyph(glyphColor)
                    "P" -> drawPhyrexianGlyph(glyphColor)
                }
            }

            if (!hasCustomVectorGlyph) {
                val fontScale = when {
                    clean.length >= 3 -> 0.44f
                    clean.length == 2 -> 0.56f
                    else -> 0.72f
                }
                val scaledFontSize = (size.value * fontScale).sp
                Text(
                    text = clean,
                    fontSize = scaledFontSize,
                    lineHeight = scaledFontSize,
                    fontWeight = FontWeight.Black,
                    color = glyphColor,
                    style = TextStyle(
                        platformStyle = androidx.compose.ui.text.PlatformTextStyle(
                            includeFontPadding = false
                        )
                    ),
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

private fun DrawScope.drawWhiteSunGlyph(color: Color) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = size.minDimension / 2f
    val rayCount = 8
    val innerR = r * 0.30f
    val outerR = r * 0.64f
    val halfAngle = (PI / rayCount).toFloat() * 0.52f

    for (i in 0 until rayCount) {
        val angle = (i * 2.0 * PI / rayCount).toFloat()
        val tipX = cx + cos(angle) * outerR
        val tipY = cy + sin(angle) * outerR
        val b1X = cx + cos(angle - halfAngle) * innerR
        val b1Y = cy + sin(angle - halfAngle) * innerR
        val b2X = cx + cos(angle + halfAngle) * innerR
        val b2Y = cy + sin(angle + halfAngle) * innerR
        val rayPath = Path().apply {
            moveTo(b1X, b1Y)
            lineTo(tipX, tipY)
            lineTo(b2X, b2Y)
            close()
        }
        drawPath(rayPath, color = color)
    }
    drawCircle(color = color, radius = r * 0.25f, center = Offset(cx, cy))
}

private fun DrawScope.drawBlueDropletGlyph(color: Color) {
    val w = size.width
    val h = size.height
    val drop = Path().apply {
        moveTo(w * 0.50f, h * 0.17f)
        cubicTo(
            w * 0.72f, h * 0.42f,
            w * 0.77f, h * 0.60f,
            w * 0.73f, h * 0.70f
        )
        cubicTo(
            w * 0.68f, h * 0.82f,
            w * 0.32f, h * 0.82f,
            w * 0.27f, h * 0.70f
        )
        cubicTo(
            w * 0.23f, h * 0.60f,
            w * 0.28f, h * 0.42f,
            w * 0.50f, h * 0.17f
        )
        close()
    }
    drawPath(drop, color = color)
}

private fun DrawScope.drawBlackSkullGlyph(color: Color) {
    val w = size.width
    val h = size.height
    val bg = Color(0xFF2B2523)
    // Cranium dome
    drawCircle(
        color = color,
        radius = w * 0.27f,
        center = Offset(w * 0.50f, h * 0.43f)
    )
    // Jaw block
    drawRect(
        color = color,
        topLeft = Offset(w * 0.36f, h * 0.53f),
        size = Size(w * 0.28f, h * 0.23f)
    )
    // Left & right eye sockets
    drawCircle(
        color = bg,
        radius = w * 0.068f,
        center = Offset(w * 0.40f, h * 0.45f)
    )
    drawCircle(
        color = bg,
        radius = w * 0.068f,
        center = Offset(w * 0.60f, h * 0.45f)
    )
    // Nasal cavity triangle
    val nose = Path().apply {
        moveTo(w * 0.50f, h * 0.51f)
        lineTo(w * 0.46f, h * 0.60f)
        lineTo(w * 0.54f, h * 0.60f)
        close()
    }
    drawPath(nose, color = bg)
    // Teeth slits
    val strokeW = (w * 0.035f).coerceAtLeast(1f)
    drawLine(bg, Offset(w * 0.44f, h * 0.65f), Offset(w * 0.44f, h * 0.76f), strokeWidth = strokeW)
    drawLine(bg, Offset(w * 0.50f, h * 0.65f), Offset(w * 0.50f, h * 0.76f), strokeWidth = strokeW)
    drawLine(bg, Offset(w * 0.56f, h * 0.65f), Offset(w * 0.56f, h * 0.76f), strokeWidth = strokeW)
}

private fun DrawScope.drawRedFlameGlyph(color: Color) {
    val w = size.width
    val h = size.height
    val flame = Path().apply {
        moveTo(w * 0.52f, h * 0.15f)
        cubicTo(
            w * 0.74f, h * 0.34f,
            w * 0.80f, h * 0.56f,
            w * 0.67f, h * 0.75f
        )
        cubicTo(
            w * 0.58f, h * 0.85f,
            w * 0.36f, h * 0.84f,
            w * 0.28f, h * 0.70f
        )
        cubicTo(
            w * 0.21f, h * 0.55f,
            w * 0.30f, h * 0.38f,
            w * 0.39f, h * 0.31f
        )
        cubicTo(
            w * 0.36f, h * 0.43f,
            w * 0.42f, h * 0.48f,
            w * 0.46f, h * 0.38f
        )
        cubicTo(
            w * 0.49f, h * 0.30f,
            w * 0.48f, h * 0.22f,
            w * 0.52f, h * 0.15f
        )
        close()
    }
    drawPath(flame, color = color)
}

private fun DrawScope.drawGreenTreeGlyph(color: Color) {
    val w = size.width
    val h = size.height
    // Trunk
    drawRect(
        color = color,
        topLeft = Offset(w * 0.43f, h * 0.55f),
        size = Size(w * 0.14f, h * 0.25f)
    )
    // Canopy clusters
    drawCircle(color = color, radius = w * 0.18f, center = Offset(w * 0.50f, h * 0.33f))
    drawCircle(color = color, radius = w * 0.15f, center = Offset(w * 0.36f, h * 0.47f))
    drawCircle(color = color, radius = w * 0.15f, center = Offset(w * 0.64f, h * 0.47f))
}

private fun DrawScope.drawColorlessDiamondGlyph(color: Color) {
    val w = size.width
    val h = size.height
    val diamond = Path().apply {
        moveTo(w * 0.50f, h * 0.17f)
        cubicTo(w * 0.55f, h * 0.43f, w * 0.57f, h * 0.45f, w * 0.83f, h * 0.50f)
        cubicTo(w * 0.57f, h * 0.55f, w * 0.55f, h * 0.57f, w * 0.50f, h * 0.83f)
        cubicTo(w * 0.45f, h * 0.57f, w * 0.43f, h * 0.55f, w * 0.17f, h * 0.50f)
        cubicTo(w * 0.43f, h * 0.45f, w * 0.45f, h * 0.43f, w * 0.50f, h * 0.17f)
        close()
    }
    drawPath(diamond, color = color)
}

private fun DrawScope.drawTapArrowGlyph(color: Color) {
    val w = size.width
    val h = size.height
    val strokeW = (w * 0.13f).coerceAtLeast(1.6f)
    // Clockwise curved tap arc
    drawArc(
        color = color,
        startAngle = 195f,
        sweepAngle = 200f,
        useCenter = false,
        topLeft = Offset(w * 0.24f, h * 0.25f),
        size = Size(w * 0.48f, h * 0.48f),
        style = Stroke(width = strokeW, cap = StrokeCap.Round)
    )
    // Bold arrowhead on the right pointing down-right
    val head = Path().apply {
        moveTo(w * 0.84f, h * 0.57f)
        lineTo(w * 0.56f, h * 0.50f)
        lineTo(w * 0.69f, h * 0.29f)
        close()
    }
    drawPath(head, color = color)
}

private fun DrawScope.drawUntapArrowGlyph(color: Color) {
    val w = size.width
    val h = size.height
    val strokeW = (w * 0.13f).coerceAtLeast(1.6f)
    // Counter-clockwise curved untap arc
    drawArc(
        color = color,
        startAngle = 345f,
        sweepAngle = -200f,
        useCenter = false,
        topLeft = Offset(w * 0.28f, h * 0.25f),
        size = Size(w * 0.48f, h * 0.48f),
        style = Stroke(width = strokeW, cap = StrokeCap.Round)
    )
    // Arrowhead on the left
    val head = Path().apply {
        moveTo(w * 0.16f, h * 0.57f)
        lineTo(w * 0.44f, h * 0.50f)
        lineTo(w * 0.31f, h * 0.29f)
        close()
    }
    drawPath(head, color = color)
}

private fun DrawScope.drawEnergyBoltGlyph(color: Color) {
    val w = size.width
    val h = size.height
    val bolt = Path().apply {
        moveTo(w * 0.56f, h * 0.16f)
        lineTo(w * 0.28f, h * 0.54f)
        lineTo(w * 0.50f, h * 0.54f)
        lineTo(w * 0.44f, h * 0.84f)
        lineTo(w * 0.72f, h * 0.46f)
        lineTo(w * 0.50f, h * 0.46f)
        close()
    }
    drawPath(bolt, color = color)
}

private fun DrawScope.drawSnowflakeGlyph(color: Color) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = size.minDimension * 0.30f
    val strokeW = (size.minDimension * 0.09f).coerceAtLeast(1.2f)
    for (i in 0 until 3) {
        val angle = (i * PI / 3.0).toFloat()
        val dx = cos(angle) * r
        val dy = sin(angle) * r
        drawLine(
            color = color,
            start = Offset(cx - dx, cy - dy),
            end = Offset(cx + dx, cy + dy),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawPhyrexianGlyph(color: Color) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = size.minDimension * 0.21f
    val strokeW = (size.minDimension * 0.10f).coerceAtLeast(1.3f)
    drawCircle(
        color = color,
        radius = r,
        center = Offset(cx, cy),
        style = Stroke(width = strokeW)
    )
    drawLine(
        color = color,
        start = Offset(cx, cy - r * 1.45f),
        end = Offset(cx, cy + r * 1.45f),
        strokeWidth = strokeW,
        cap = StrokeCap.Round
    )
}

/**
 * Renders MTG Oracle rules text with inline vector mana symbols (`{W}`, `{U}`, `{B}`, `{R}`, `{G}`, `{C}`, `{1}`)
 * and tap/untap icons (`{T}`, `{Q}`) replacing raw bracketed text.
 */
@Composable
fun OracleTextWithInlineMana(
    oracleText: String?,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 15.sp,
    lineHeight: TextUnit = 22.sp,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    maxLines: Int = Int.MAX_VALUE
) {
    val rawText = oracleText?.takeIf { it.isNotBlank() }
    if (rawText == null) {
        Text(
            text = "No Oracle rules text available for this card.",
            fontSize = fontSize,
            lineHeight = lineHeight,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
        )
        return
    }

    val (annotatedText, inlineSymbols) = remember(rawText) {
        val symbols = linkedSetOf<String>()
        val annotated = buildAnnotatedString {
            var lastIndex = 0
            for (match in MANA_SYMBOL_REGEX.findAll(rawText)) {
                if (match.range.first > lastIndex) {
                    append(rawText.substring(lastIndex, match.range.first))
                }
                val sym = match.groupValues[1].trim().uppercase()
                if (sym.isNotEmpty()) {
                    symbols.add(sym)
                    appendInlineContent(id = "pip_$sym", alternateText = "{$sym}")
                } else {
                    append(match.value)
                }
                lastIndex = match.range.last + 1
            }
            if (lastIndex < rawText.length) {
                append(rawText.substring(lastIndex))
            }
        }
        annotated to symbols
    }

    val pipSizeDp = (fontSize.value * 1.12f).dp
    val placeholderSp = (fontSize.value * 1.22f).sp

    val inlineContentMap = remember(inlineSymbols, fontSize) {
        inlineSymbols.associate { sym ->
            val isHybrid = sym.contains("/")
            val pipWidthSp = if (isHybrid) (placeholderSp.value * 1.08f).sp else placeholderSp
            "pip_$sym" to InlineTextContent(
                placeholder = Placeholder(
                    width = pipWidthSp,
                    height = placeholderSp,
                    placeholderVerticalAlign = PlaceholderVerticalAlign.Center
                )
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    ManaSymbolPip(
                        symbol = sym,
                        size = if (isHybrid) pipSizeDp * 1.06f else pipSizeDp
                    )
                }
            }
        }
    }

    Text(
        text = annotatedText,
        inlineContent = inlineContentMap,
        fontSize = fontSize,
        lineHeight = lineHeight,
        color = textColor,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}
