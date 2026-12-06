package com.omnislate.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnislate.app.data.network.IncomingMatchInvite
import com.omnislate.app.data.network.RoomChatMessage
import com.omnislate.app.game.model.formatMatchTimer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

object ArenaIcons {
    val Play: ImageVector by lazy {
        ImageVector.Builder("Play", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(8f, 5.14f)
                verticalLineTo(18.86f)
                lineTo(19f, 12f)
                close()
            }
        }.build()
    }

    val Cards: ImageVector by lazy {
        ImageVector.Builder("Cards", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 4f)
                horizontalLineTo(15f)
                arcTo(2f, 2f, 0f, false, true, 17f, 6f)
                verticalLineTo(17f)
                arcTo(2f, 2f, 0f, false, true, 15f, 19f)
                horizontalLineTo(6f)
                arcTo(2f, 2f, 0f, false, true, 4f, 17f)
                verticalLineTo(6f)
                arcTo(2f, 2f, 0f, false, true, 6f, 4f)
                close()
                moveTo(17f, 7f)
                horizontalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 21f, 9f)
                verticalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 19f, 21f)
                horizontalLineTo(9f)
                arcTo(2f, 2f, 0f, false, true, 7f, 19f)
            }
        }.build()
    }

    val People: ImageVector by lazy {
        ImageVector.Builder("People", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(16f, 21f)
                verticalLineTo(19f)
                arcTo(4f, 4f, 0f, false, false, 12f, 15f)
                horizontalLineTo(6f)
                arcTo(4f, 4f, 0f, false, false, 2f, 19f)
                verticalLineTo(21f)
                moveTo(9f, 11f)
                arcTo(4f, 4f, 0f, true, false, 9f, 3f)
                arcTo(4f, 4f, 0f, true, false, 9f, 11f)
                moveTo(22f, 21f)
                verticalLineTo(19f)
                arcTo(4f, 4f, 0f, false, false, 19f, 15.13f)
                moveTo(16f, 3.13f)
                arcTo(4f, 4f, 0f, false, true, 16f, 10.87f)
            }
        }.build()
    }

    val Database: ImageVector by lazy {
        ImageVector.Builder("Database", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 2f)
                curveTo(16.97f, 2f, 21f, 3.34f, 21f, 5f)
                curveTo(21f, 6.66f, 16.97f, 8f, 12f, 8f)
                curveTo(7.03f, 8f, 3f, 6.66f, 3f, 5f)
                curveTo(3f, 3.34f, 7.03f, 2f, 12f, 2f)
                moveTo(21f, 12f)
                curveTo(21f, 13.66f, 16.97f, 15f, 12f, 15f)
                curveTo(7.03f, 15f, 3f, 13.66f, 3f, 12f)
                moveTo(3f, 5f)
                verticalLineTo(19f)
                curveTo(3f, 20.66f, 7.03f, 22f, 12f, 22f)
                curveTo(16.97f, 22f, 21f, 20.66f, 21f, 19f)
                verticalLineTo(5f)
            }
        }.build()
    }

    val Search: ImageVector by lazy {
        ImageVector.Builder("Search", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(11f, 19f)
                arcTo(8f, 8f, 0f, true, false, 11f, 3f)
                arcTo(8f, 8f, 0f, true, false, 11f, 19f)
                moveTo(21f, 21f)
                lineTo(16.65f, 16.65f)
            }
        }.build()
    }

    val Folder: ImageVector by lazy {
        ImageVector.Builder("Folder", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(22f, 19f)
                arcTo(2f, 2f, 0f, false, true, 20f, 21f)
                horizontalLineTo(4f)
                arcTo(2f, 2f, 0f, false, true, 2f, 19f)
                verticalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 4f, 3f)
                horizontalLineTo(9f)
                lineTo(11f, 6f)
                horizontalLineTo(20f)
                arcTo(2f, 2f, 0f, false, true, 22f, 8f)
                close()
            }
        }.build()
    }

    val Clipboard: ImageVector by lazy {
        ImageVector.Builder("Clipboard", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(16f, 4f)
                horizontalLineTo(18f)
                arcTo(2f, 2f, 0f, false, true, 20f, 6f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, false, true, 18f, 22f)
                horizontalLineTo(6f)
                arcTo(2f, 2f, 0f, false, true, 4f, 20f)
                verticalLineTo(6f)
                arcTo(2f, 2f, 0f, false, true, 6f, 4f)
                horizontalLineTo(8f)
                moveTo(9f, 2f)
                horizontalLineTo(15f)
                verticalLineTo(6f)
                horizontalLineTo(9f)
                close()
            }
        }.build()
    }

    val Globe: ImageVector by lazy {
        ImageVector.Builder("Globe", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 22f)
                arcTo(10f, 10f, 0f, true, false, 12f, 2f)
                arcTo(10f, 10f, 0f, true, false, 12f, 22f)
                moveTo(2f, 12f)
                horizontalLineTo(22f)
                moveTo(12f, 2f)
                curveTo(14.5f, 4.7f, 16f, 8.2f, 16f, 12f)
                curveTo(16f, 15.8f, 14.5f, 19.3f, 12f, 22f)
                curveTo(9.5f, 19.3f, 8f, 15.8f, 8f, 12f)
                curveTo(8f, 8.2f, 9.5f, 4.7f, 12f, 2f)
            }
        }.build()
    }

    val Crown: ImageVector by lazy {
        ImageVector.Builder("Crown", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3f, 18f)
                horizontalLineTo(21f)
                moveTo(4f, 15f)
                lineTo(2f, 6f)
                lineTo(8f, 10f)
                lineTo(12f, 4f)
                lineTo(16f, 10f)
                lineTo(22f, 6f)
                lineTo(20f, 15f)
                close()
            }
        }.build()
    }

    val Refresh: ImageVector by lazy {
        ImageVector.Builder("Refresh", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(23f, 4f)
                verticalLineTo(10f)
                horizontalLineTo(17f)
                moveTo(1f, 20f)
                verticalLineTo(14f)
                horizontalLineTo(7f)
                moveTo(3.51f, 9f)
                arcTo(9f, 9f, 0f, false, true, 18.36f, 5.64f)
                lineTo(23f, 10f)
                moveTo(1f, 14f)
                lineTo(5.64f, 18.36f)
                arcTo(9f, 9f, 0f, false, false, 20.49f, 15f)
            }
        }.build()
    }

    val Trash: ImageVector by lazy {
        ImageVector.Builder("Trash", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3f, 6f)
                horizontalLineTo(21f)
                moveTo(8f, 6f)
                verticalLineTo(4f)
                arcTo(2f, 2f, 0f, false, true, 10f, 2f)
                horizontalLineTo(14f)
                arcTo(2f, 2f, 0f, false, true, 16f, 4f)
                verticalLineTo(6f)
                moveTo(19f, 6f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, false, true, 17f, 22f)
                horizontalLineTo(7f)
                arcTo(2f, 2f, 0f, false, true, 5f, 20f)
                verticalLineTo(6f)
            }
        }.build()
    }

    val Copy: ImageVector by lazy {
        ImageVector.Builder("Copy", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9f, 9f)
                horizontalLineTo(20f)
                arcTo(2f, 2f, 0f, false, true, 22f, 11f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, false, true, 20f, 22f)
                horizontalLineTo(9f)
                arcTo(2f, 2f, 0f, false, true, 7f, 20f)
                verticalLineTo(11f)
                arcTo(2f, 2f, 0f, false, true, 9f, 9f)
                close()
                moveTo(5f, 15f)
                horizontalLineTo(4f)
                arcTo(2f, 2f, 0f, false, true, 2f, 13f)
                verticalLineTo(4f)
                arcTo(2f, 2f, 0f, false, true, 4f, 2f)
                horizontalLineTo(13f)
                arcTo(2f, 2f, 0f, false, true, 15f, 4f)
                verticalLineTo(5f)
            }
        }.build()
    }

    val Bolt: ImageVector by lazy {
        ImageVector.Builder("Bolt", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(13f, 2f)
                lineTo(3f, 14f)
                horizontalLineTo(12f)
                lineTo(11f, 22f)
                lineTo(21f, 10f)
                horizontalLineTo(12f)
                close()
            }
        }.build()
    }

    val Check: ImageVector by lazy {
        ImageVector.Builder("Check", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(20f, 6f)
                lineTo(9f, 17f)
                lineTo(4f, 12f)
            }
        }.build()
    }

    val Close: ImageVector by lazy {
        ImageVector.Builder("Close", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(18f, 6f)
                lineTo(6f, 18f)
                moveTo(6f, 6f)
                lineTo(18f, 18f)
            }
        }.build()
    }

    val Filter: ImageVector by lazy {
        ImageVector.Builder("Filter", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(22f, 3f)
                horizontalLineTo(2f)
                lineTo(10f, 12.46f)
                verticalLineTo(19f)
                lineTo(14f, 21f)
                verticalLineTo(12.46f)
                close()
            }
        }.build()
    }

    val Plus: ImageVector by lazy {
        ImageVector.Builder("Plus", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 5f)
                verticalLineTo(19f)
                moveTo(5f, 12f)
                horizontalLineTo(19f)
            }
        }.build()
    }

    val Minus: ImageVector by lazy {
        ImageVector.Builder("Minus", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 12f)
                horizontalLineTo(19f)
            }
        }.build()
    }

    val Edit: ImageVector by lazy {
        ImageVector.Builder("Edit", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(17f, 3f)
                arcTo(2.83f, 2.83f, 0f, false, true, 21f, 7f)
                lineTo(7.5f, 20.5f)
                lineTo(2f, 22f)
                lineTo(3.5f, 16.5f)
                close()
            }
        }.build()
    }

    val Save: ImageVector by lazy {
        ImageVector.Builder("Save", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(19f, 21f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 3f, 19f)
                verticalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 5f, 3f)
                horizontalLineTo(16f)
                lineTo(21f, 8f)
                verticalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 19f, 21f)
                close()
                moveTo(17f, 21f)
                verticalLineTo(13f)
                horizontalLineTo(7f)
                verticalLineTo(21f)
                moveTo(7f, 3f)
                verticalLineTo(8f)
                horizontalLineTo(15f)
            }
        }.build()
    }

    val Menu: ImageVector by lazy {
        ImageVector.Builder("Menu", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(4f, 6f); horizontalLineTo(20f)
                moveTo(4f, 12f); horizontalLineTo(20f)
                moveTo(4f, 18f); horizontalLineTo(20f)
            }
        }.build()
    }

    val Undo: ImageVector by lazy {
        ImageVector.Builder("Undo", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9f, 14f)
                lineTo(4f, 9f)
                lineTo(9f, 4f)
                moveTo(4f, 9f)
                horizontalLineTo(15f)
                arcTo(5f, 5f, 0f, true, true, 15f, 19f)
                horizontalLineTo(11f)
            }
        }.build()
    }

    val Chat: ImageVector by lazy {
        ImageVector.Builder("Chat", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(21f, 11.5f)
                arcTo(8.38f, 8.38f, 0f, false, true, 20.1f, 15.3f)
                arcTo(8.5f, 8.5f, 0f, false, true, 12.5f, 20f)
                arcTo(8.38f, 8.38f, 0f, false, true, 8.7f, 19.1f)
                lineTo(3f, 21f)
                lineTo(4.9f, 15.3f)
                arcTo(8.38f, 8.38f, 0f, false, true, 4f, 11.5f)
                arcTo(8.5f, 8.5f, 0f, false, true, 8.7f, 3.9f)
                arcTo(8.38f, 8.38f, 0f, false, true, 12.5f, 3f)
                horizontalLineTo(13f)
                arcTo(8.48f, 8.48f, 0f, false, true, 21f, 11f)
                close()
            }
        }.build()
    }

    val Dice: ImageVector by lazy {
        ImageVector.Builder("Dice", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 3f)
                horizontalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 21f, 5f)
                verticalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 19f, 21f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 3f, 19f)
                verticalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 5f, 3f)
                close()
                moveTo(8.5f, 8.5f); lineTo(8.51f, 8.5f)
                moveTo(15.5f, 8.5f); lineTo(15.51f, 8.5f)
                moveTo(12f, 12f); lineTo(12.01f, 12f)
                moveTo(8.5f, 15.5f); lineTo(8.51f, 15.5f)
                moveTo(15.5f, 15.5f); lineTo(15.51f, 15.5f)
            }
        }.build()
    }

    val Heart: ImageVector by lazy {
        ImageVector.Builder("Heart", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(19f, 14f)
                curveTo(20.49f, 12.54f, 22f, 10.79f, 22f, 8.5f)
                arcTo(5.5f, 5.5f, 0f, false, false, 16.5f, 3f)
                curveTo(14.74f, 3f, 13.5f, 3.5f, 12f, 5f)
                curveTo(10.5f, 3.5f, 9.26f, 3f, 7.5f, 3f)
                arcTo(5.5f, 5.5f, 0f, false, false, 2f, 8.5f)
                curveTo(2f, 10.8f, 3.5f, 12.55f, 5f, 14f)
                lineTo(12f, 21f)
                close()
            }
        }.build()
    }

    val Skull: ImageVector by lazy {
        ImageVector.Builder("Skull", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(8f, 18f)
                verticalLineTo(21f)
                horizontalLineTo(16f)
                verticalLineTo(18f)
                arcTo(8f, 8f, 0f, true, false, 8f, 18f)
                moveTo(9.5f, 12f); lineTo(9.51f, 12f)
                moveTo(14.5f, 12f); lineTo(14.51f, 12f)
                moveTo(12f, 18f); verticalLineTo(21f)
            }
        }.build()
    }

    val Swords: ImageVector by lazy {
        ImageVector.Builder("Swords", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(14.5f, 17.5f); lineTo(3f, 6f); verticalLineTo(3f); horizontalLineTo(6f); lineTo(17.5f, 14.5f)
                moveTo(13f, 19f); lineTo(19f, 13f)
                moveTo(16f, 16f); lineTo(20f, 20f)
                moveTo(19f, 21f); lineTo(21f, 19f)
                moveTo(14.5f, 6.5f); lineTo(18f, 3f); horizontalLineTo(21f); verticalLineTo(6f); lineTo(17.5f, 9.5f)
                moveTo(5f, 14f); lineTo(9f, 18f)
                moveTo(7f, 17f); lineTo(4f, 20f)
                moveTo(3f, 19f); lineTo(5f, 21f)
            }
        }.build()
    }

    val Shield: ImageVector by lazy {
        ImageVector.Builder("Shield", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 22f)
                curveTo(12f, 22f, 20f, 18f, 20f, 12f)
                verticalLineTo(5f)
                lineTo(12f, 2f)
                lineTo(4f, 5f)
                verticalLineTo(12f)
                curveTo(4f, 18f, 12f, 22f, 12f, 22f)
                close()
            }
        }.build()
    }

    val Lock: ImageVector by lazy {
        ImageVector.Builder("Lock", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 11f)
                horizontalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 21f, 13f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, false, true, 19f, 22f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 3f, 20f)
                verticalLineTo(13f)
                arcTo(2f, 2f, 0f, false, true, 5f, 11f)
                close()
                moveTo(7f, 11f)
                verticalLineTo(7f)
                arcTo(5f, 5f, 0f, false, true, 17f, 7f)
                verticalLineTo(11f)
            }
        }.build()
    }

    val Unlock: ImageVector by lazy {
        ImageVector.Builder("Unlock", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 11f)
                horizontalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 21f, 13f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, false, true, 19f, 22f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 3f, 20f)
                verticalLineTo(13f)
                arcTo(2f, 2f, 0f, false, true, 5f, 11f)
                close()
                moveTo(7f, 11f)
                verticalLineTo(7f)
                arcTo(5f, 5f, 0f, false, true, 16.9f, 6f)
            }
        }.build()
    }

    val Eye: ImageVector by lazy {
        ImageVector.Builder("Eye", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(2f, 12f)
                curveTo(4.5f, 6.5f, 8.2f, 5f, 12f, 5f)
                curveTo(15.8f, 5f, 19.5f, 6.5f, 22f, 12f)
                curveTo(19.5f, 17.5f, 15.8f, 19f, 12f, 19f)
                curveTo(8.2f, 19f, 4.5f, 17.5f, 2f, 12f)
                close()
                moveTo(15f, 12f)
                arcTo(3f, 3f, 0f, true, true, 9f, 12f)
                arcTo(3f, 3f, 0f, true, true, 15f, 12f)
            }
        }.build()
    }

    val Sparkles: ImageVector by lazy {
        ImageVector.Builder("Sparkles", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3f)
                lineTo(13.9f, 8.8f)
                lineTo(19.7f, 10.7f)
                lineTo(13.9f, 12.6f)
                lineTo(12f, 18.4f)
                lineTo(10.1f, 12.6f)
                lineTo(4.3f, 10.7f)
                lineTo(10.1f, 8.8f)
                close()
                moveTo(19f, 3f); verticalLineTo(7f)
                moveTo(17f, 5f); horizontalLineTo(21f)
                moveTo(5f, 17f); verticalLineTo(21f)
                moveTo(3f, 19f); horizontalLineTo(7f)
            }
        }.build()
    }

    val Layers: ImageVector by lazy {
        ImageVector.Builder("Layers", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 2f)
                lineTo(2f, 7f)
                lineTo(12f, 12f)
                lineTo(22f, 7f)
                close()
                moveTo(2f, 17f)
                lineTo(12f, 22f)
                lineTo(22f, 17f)
                moveTo(2f, 12f)
                lineTo(12f, 17f)
                lineTo(22f, 12f)
            }
        }.build()
    }

    val Target: ImageVector by lazy {
        ImageVector.Builder("Target", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(21f, 12f)
                arcTo(9f, 9f, 0f, true, true, 3f, 12f)
                arcTo(9f, 9f, 0f, true, true, 21f, 12f)
                moveTo(17f, 12f)
                arcTo(5f, 5f, 0f, true, true, 7f, 12f)
                arcTo(5f, 5f, 0f, true, true, 17f, 12f)
                moveTo(13f, 12f)
                arcTo(1f, 1f, 0f, true, true, 11f, 12f)
                arcTo(1f, 1f, 0f, true, true, 13f, 12f)
            }
        }.build()
    }

    val Link: ImageVector by lazy {
        ImageVector.Builder("Link", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(10f, 13f)
                arcTo(5f, 5f, 0f, false, false, 17.54f, 13.54f)
                lineTo(20.54f, 10.54f)
                arcTo(5f, 5f, 0f, false, false, 13.47f, 3.47f)
                lineTo(11.75f, 5.18f)
                moveTo(14f, 11f)
                arcTo(5f, 5f, 0f, false, false, 6.46f, 10.46f)
                lineTo(3.46f, 13.46f)
                arcTo(5f, 5f, 0f, false, false, 10.53f, 20.53f)
                lineTo(12.24f, 18.82f)
            }
        }.build()
    }

    val ChevronDown: ImageVector by lazy {
        ImageVector.Builder("ChevronDown", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 9f)
                lineTo(12f, 15f)
                lineTo(18f, 9f)
            }
        }.build()
    }

    val ChevronUp: ImageVector by lazy {
        ImageVector.Builder("ChevronUp", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(18f, 15f)
                lineTo(12f, 9f)
                lineTo(6f, 15f)
            }
        }.build()
    }

    val SpreadGrid: ImageVector by lazy {
        ImageVector.Builder("SpreadGrid", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3f, 3f); horizontalLineTo(10f); verticalLineTo(10f); horizontalLineTo(3f); close()
                moveTo(14f, 3f); horizontalLineTo(21f); verticalLineTo(10f); horizontalLineTo(14f); close()
                moveTo(3f, 14f); horizontalLineTo(10f); verticalLineTo(21f); horizontalLineTo(3f); close()
                moveTo(14f, 14f); horizontalLineTo(21f); verticalLineTo(21f); horizontalLineTo(14f); close()
            }
        }.build()
    }

    val Settings: ImageVector by lazy {
        ImageVector.Builder("Settings", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Center circle
                moveTo(15f, 12f)
                arcTo(3f, 3f, 0f, true, true, 9f, 12f)
                arcTo(3f, 3f, 0f, true, true, 15f, 12f)
                close()
                // Outer gear contour
                moveTo(19.4f, 15f)
                arcTo(1.65f, 1.65f, 0f, false, false, 19.73f, 16.82f)
                lineTo(19.79f, 16.88f)
                arcTo(2f, 2f, 0f, true, true, 16.96f, 19.71f)
                lineTo(16.9f, 19.65f)
                arcTo(1.65f, 1.65f, 0f, false, false, 15.08f, 19.32f)
                arcTo(1.65f, 1.65f, 0f, false, false, 14.08f, 20.83f)
                verticalLineTo(21f)
                arcTo(2f, 2f, 0f, true, true, 10.08f, 21f)
                verticalLineTo(20.91f)
                arcTo(1.65f, 1.65f, 0f, false, false, 9f, 19.4f)
                arcTo(1.65f, 1.65f, 0f, false, false, 7.18f, 19.73f)
                lineTo(7.12f, 19.79f)
                arcTo(2f, 2f, 0f, true, true, 4.29f, 16.96f)
                lineTo(4.35f, 16.9f)
                arcTo(1.65f, 1.65f, 0f, false, false, 4.68f, 15.08f)
                arcTo(1.65f, 1.65f, 0f, false, false, 3.17f, 14.08f)
                horizontalLineTo(3f)
                arcTo(2f, 2f, 0f, true, true, 3f, 10.08f)
                horizontalLineTo(3.09f)
                arcTo(1.65f, 1.65f, 0f, false, false, 4.6f, 9f)
                arcTo(1.65f, 1.65f, 0f, false, false, 4.27f, 7.18f)
                lineTo(4.21f, 7.12f)
                arcTo(2f, 2f, 0f, true, true, 7.04f, 4.29f)
                lineTo(7.1f, 4.35f)
                arcTo(1.65f, 1.65f, 0f, false, false, 8.92f, 4.68f)
                horizontalLineTo(9f)
                arcTo(1.65f, 1.65f, 0f, false, false, 10f, 3.17f)
                verticalLineTo(3f)
                arcTo(2f, 2f, 0f, true, true, 14f, 3f)
                verticalLineTo(3.09f)
                arcTo(1.65f, 1.65f, 0f, false, false, 15f, 4.6f)
                arcTo(1.65f, 1.65f, 0f, false, false, 16.82f, 4.27f)
                lineTo(16.88f, 4.21f)
                arcTo(2f, 2f, 0f, true, true, 19.71f, 7.04f)
                lineTo(19.65f, 7.1f)
                arcTo(1.65f, 1.65f, 0f, false, false, 19.32f, 8.92f)
                verticalLineTo(9f)
                arcTo(1.65f, 1.65f, 0f, false, false, 20.83f, 10f)
                horizontalLineTo(21f)
                arcTo(2f, 2f, 0f, true, true, 21f, 14f)
                horizontalLineTo(20.91f)
                arcTo(1.65f, 1.65f, 0f, false, false, 19.4f, 15f)
                close()
            }
        }.build()
    }

    val Share: ImageVector by lazy {
        ImageVector.Builder("Share", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(21f, 5f)
                arcTo(3f, 3f, 0f, true, true, 15f, 5f)
                arcTo(3f, 3f, 0f, true, true, 21f, 5f)
                close()
                moveTo(9f, 12f)
                arcTo(3f, 3f, 0f, true, true, 3f, 12f)
                arcTo(3f, 3f, 0f, true, true, 9f, 12f)
                close()
                moveTo(21f, 19f)
                arcTo(3f, 3f, 0f, true, true, 15f, 19f)
                arcTo(3f, 3f, 0f, true, true, 21f, 19f)
                close()
                moveTo(8.59f, 13.51f)
                lineTo(15.42f, 17.49f)
                moveTo(15.41f, 6.51f)
                lineTo(8.59f, 10.49f)
            }
        }.build()
    }

    val Download: ImageVector by lazy {
        ImageVector.Builder("Download", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(21f, 15f)
                verticalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 19f, 21f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 3f, 19f)
                verticalLineTo(15f)
                moveTo(7f, 10f)
                lineTo(12f, 15f)
                lineTo(17f, 10f)
                moveTo(12f, 15f)
                verticalLineTo(3f)
            }
        }.build()
    }

    val Image: ImageVector by lazy {
        ImageVector.Builder("Image", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 3f)
                horizontalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 21f, 5f)
                verticalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 19f, 21f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 3f, 19f)
                verticalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 5f, 3f)
                close()
                moveTo(10.5f, 9f)
                arcTo(1.5f, 1.5f, 0f, true, true, 7.5f, 9f)
                arcTo(1.5f, 1.5f, 0f, true, true, 10.5f, 9f)
                close()
                moveTo(21f, 15f)
                lineTo(16f, 10f)
                lineTo(5f, 21f)
            }
        }.build()
    }

    val Help: ImageVector by lazy {
        ImageVector.Builder("Help", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(22f, 12f)
                arcTo(10f, 10f, 0f, true, true, 2f, 12f)
                arcTo(10f, 10f, 0f, true, true, 22f, 12f)
                close()
                moveTo(9.09f, 9f)
                arcTo(3f, 3f, 0f, false, true, 14.92f, 10f)
                curveTo(14.92f, 12f, 11.92f, 12.75f, 11.92f, 14.25f)
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(13.05f, 17.5f)
                arcTo(1.1f, 1.1f, 0f, true, true, 10.85f, 17.5f)
                arcTo(1.1f, 1.1f, 0f, true, true, 13.05f, 17.5f)
                close()
            }
        }.build()
    }
}

// ============================================================================
// NON-INTERACTIVE SCROLLBAR INDICATORS (VISIBLE ONLY WHEN CONTENT OVERFLOWS)
// ============================================================================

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

@Composable
fun ArenaBottomNavigationBar(
    currentDestination: AppDestination,
    onlineFriendCount: Int,
    hasPendingInvite: Boolean,
    onSelectHome: () -> Unit,
    onSelectMultiplayer: () -> Unit,
    onSelectOracle: () -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationBar(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp
    ) {
        NavigationBarItem(
            selected = currentDestination == AppDestination.HOME,
            onClick = onSelectHome,
            icon = {
                Icon(
                    imageVector = ArenaIcons.Cards,
                    contentDescription = "Play & Decks",
                    modifier = Modifier.size(22.dp)
                )
            },
            label = {
                Text(
                    text = "Play & Decks",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (currentDestination == AppDestination.HOME) FontWeight.Bold else FontWeight.Medium
                )
            },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.primary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )

        NavigationBarItem(
            selected = currentDestination == AppDestination.MULTIPLAYER_LOBBY,
            onClick = onSelectMultiplayer,
            icon = {
                Box {
                    Icon(
                        imageVector = ArenaIcons.People,
                        contentDescription = "Multiplayer",
                        modifier = Modifier.size(22.dp)
                    )
                    if (hasPendingInvite || onlineFriendCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (hasPendingInvite) MaterialTheme.colorScheme.tertiary
                                    else MaterialTheme.colorScheme.secondary
                                )
                        )
                    }
                }
            },
            label = {
                Text(
                    text = if (onlineFriendCount > 0) "Lobby ($onlineFriendCount)" else "Multiplayer",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (currentDestination == AppDestination.MULTIPLAYER_LOBBY) FontWeight.Bold else FontWeight.Medium
                )
            },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.primary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )

        NavigationBarItem(
            selected = currentDestination == AppDestination.ORACLE_TOOLS,
            onClick = onSelectOracle,
            icon = {
                Icon(
                    imageVector = ArenaIcons.Database,
                    contentDescription = "Cards & DB",
                    modifier = Modifier.size(22.dp)
                )
            },
            label = {
                Text(
                    text = "Cards & DB",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (currentDestination == AppDestination.ORACLE_TOOLS) FontWeight.Bold else FontWeight.Medium
                )
            },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.primary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
    }
}

@Composable
fun ArenaSectionCard(
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = accentColor?.copy(alpha = 0.45f)
                ?: MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
fun ArenaSectionHeader(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accentColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.30f)),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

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

@Composable
fun ArenaStatusPill(
    text: String,
    color: Color = MaterialTheme.colorScheme.primary,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    monospace: Boolean = false
) {
    val view = LocalView.current
    var flashTrigger by remember { mutableIntStateOf(0) }
    val flashAnim = remember { Animatable(0f) }

    LaunchedEffect(flashTrigger) {
        if (flashTrigger > 0) {
            flashAnim.snapTo(1f)
            flashAnim.animateTo(0f, animationSpec = tween(durationMillis = 220))
        }
    }

    val flash = flashAnim.value
    val bgAlpha = (0.14f + flash * 0.48f).coerceIn(0f, 1f)
    val borderAlpha = (0.35f + flash * 0.65f).coerceIn(0f, 1f)
    val scale = 1f + flash * 0.05f

    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = bgAlpha),
        border = BorderStroke(if (flash > 0.1f) 1.5.dp else 1.dp, color.copy(alpha = borderAlpha)),
        modifier = if (onClick != null) {
            Modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(RoundedCornerShape(50))
                .clickable {
                    performArenaClickHaptic(view)
                    flashTrigger++
                    onClick()
                }
        } else {
            Modifier
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (flash > 0.35f) Color.White else color,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = text,
                style = if (monospace) {
                    MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace)
                } else {
                    MaterialTheme.typography.labelSmall
                },
                fontWeight = FontWeight.Bold,
                color = if (flash > 0.35f) Color.White else color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ArenaSegmentedSelector(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEachIndexed { index, label ->
                val isSelected = index == selectedIndex
                var flashTrigger by remember { mutableIntStateOf(0) }
                val flashAnim = remember { Animatable(0f) }
                LaunchedEffect(flashTrigger) {
                    if (flashTrigger > 0) {
                        flashAnim.snapTo(1f)
                        flashAnim.animateTo(0f, animationSpec = tween(durationMillis = 220))
                    }
                }
                val flash = flashAnim.value
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = when {
                        flash > 0.05f -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f + flash * 0.4f)
                        isSelected -> MaterialTheme.colorScheme.primaryContainer
                        else -> Color.Transparent
                    },
                    border = if (isSelected || flash > 0.05f) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f + flash * 0.45f))
                    } else {
                        null
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable {
                            performArenaClickHaptic(view)
                            flashTrigger++
                            onSelect(index)
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected || flash > 0.2f) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun IncomingInviteBanner(
    invite: IncomingMatchInvite,
    onAccept: () -> Unit,
    onDismiss: () -> Unit
) {
    val emerald = MaterialTheme.colorScheme.tertiary
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        border = BorderStroke(1.5.dp, emerald.copy(alpha = 0.75f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFF064E3B),
                            Color(0xFF0A362B)
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = emerald.copy(alpha = 0.2f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = ArenaIcons.Bolt,
                            contentDescription = null,
                            tint = emerald,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    val isResumeInvite = !invite.resumedMatchId.isNullOrBlank()
                    Text(
                        text = when {
                            isResumeInvite && invite.hostIsLiveInMatch ->
                                "Reconnect to Live Match #${invite.resumedMatchId} • ${invite.hostDisplayName}"
                            isResumeInvite ->
                                "Resume Match #${invite.resumedMatchId} • ${invite.hostDisplayName}"
                            else ->
                                "Match Invite from ${invite.hostDisplayName}"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = when {
                            isResumeInvite && invite.hostIsLiveInMatch -> {
                                val turnPart = if (invite.resumedTurnNumber > 0) "Turn ${invite.resumedTurnNumber} • " else ""
                                "${turnPart}${invite.hostDisplayName} is live on the tabletop — tap to jump right back in"
                            }
                            isResumeInvite -> {
                                val turnPart = if (invite.resumedTurnNumber > 0) "Turn ${invite.resumedTurnNumber} • " else ""
                                "${turnPart}Join your saved seat (Host: ${invite.hostFriendCode})"
                            }
                            else ->
                                "Friend Code ${invite.hostFriendCode} • Join immediately with your active deck"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFA7F3D0)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAccept,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = emerald,
                        contentColor = Color(0xFF022C22)
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = ArenaIcons.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (!invite.resumedMatchId.isNullOrBlank()) "Join Resumed Match" else "Accept & Join",
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = onDismiss,
                    border = BorderStroke(1.dp, Color(0xFFA7F3D0).copy(alpha = 0.45f))
                ) {
                    Text("Decline", color = Color(0xFFD1FAE5))
                }
            }
        }
    }
}

@Composable
fun RoomMessageTopPopupBanner(
    message: RoomChatMessage?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    LaunchedEffect(message?.id) {
        if (message != null) {
            performArenaNotificationHaptic(view)
        }
    }

    AnimatedVisibility(
        visible = message != null,
        enter = slideInVertically(initialOffsetY = { -it - 40 }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it - 40 }) + fadeOut(),
        modifier = modifier
    ) {
        val msg = message ?: return@AnimatedVisibility
        val accent = Color(0xFF38BDF8)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF0F172A).copy(alpha = 0.96f),
            border = BorderStroke(1.5.dp, accent.copy(alpha = 0.72f)),
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onDismiss)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF0C4A6E).copy(alpha = 0.55f),
                                Color(0xFF0F172A).copy(alpha = 0.96f)
                            )
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = msg.senderName.trim().take(1).uppercase().ifEmpty { "?" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = accent
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = msg.senderName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = msg.matchElapsedSeconds?.let {
                                "• ⏱ ${formatMatchTimer(it)}"
                            } ?: "• Game Room",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = msg.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFE2E8F0),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.08f),
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "✕",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF94A3B8),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// MTG MANA, TAP & ORACLE SYMBOL RENDERING
// ============================================================================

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


