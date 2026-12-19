package com.omnislate.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.net.toUri
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameZone
import java.io.File
import kotlin.math.sin
import kotlin.random.Random

/** Generated faces for the offline smoke test. Store captures always use the Oracle catalog. */
internal object StoreDemoCards {
    private val names = listOf(
        "Skyglass", "Ash Coast", "Star Reader", "Gale Kite", "First Light",
        "Night Watch", "Sun Spire", "Opal Gate", "Pale Mirror", "Dust Vale",
        "Far Beacon", "Amber Storm", "Lake Drake", "Briar Court", "Echo Isle"
    )
    private val skies = listOf(
        0xFF3BA8DC, 0xFFFF794C, 0xFFB48DFD, 0xFF67DFBD, 0xFFFFC556
    ).map { it.toInt() }

    fun create(directory: File): List<CardInstance> = names.mapIndexed { i, title ->
        val type = when (i) {
            0, 1, 6, 9, 13, 14 -> "Land"
            2, 3, 5, 12 -> "Creature — Spirit"
            4, 11 -> "Instant"
            else -> "Artifact"
        }
        val stats = if (type.startsWith("Creature")) (i % 4 + 1).toString() else null
        val effect = when {
            stats != null -> "Flying"
            type == "Land" -> "Tap to add one mana."
            i == 4 -> "You gain 3 life."
            else -> "Draw a card."
        }
        val file = File(directory, "sample-$i.png")
        drawLandscape(file, i, title, type, effect, stats)
        CardInstance("sample-$i", "sample-$i", title,
            manaCost = if (type == "Land") null else "{${i % 4 + 1}}",
            typeLine = type, oracleText = effect, power = stats, toughness = stats,
            imageUri = file.toUri().toString(), ownerId = "p1", controllerId = "p1", zone = GameZone.HAND)
    }

    private fun drawLandscape(file: File, seed: Int, name: String, type: String, effect: String, stats: String?) {
        val random = Random(971 + seed)
        val bitmap = Bitmap.createBitmap(360, 504, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val ink = 0xFF081122.toInt()
        val accent = skies[seed % skies.size]
        fun label(text: String, x: Float, y: Float, size: Float, color: Int, bold: Boolean = true) {
            paint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            paint.color = color
            paint.textSize = size
            canvas.drawText(text, x, y, paint)
        }
        canvas.drawColor(ink)
        paint.color = accent
        canvas.drawRoundRect(7f, 7f, 353f, 497f, 21f, 21f, paint)
        paint.color = ink
        canvas.drawRoundRect(11f, 11f, 349f, 493f, 18f, 18f, paint)
        label(name, 25f, 49f, 29f, Color.WHITE)
        if (type != "Land") label((seed % 4 + 1).toString(), 305f, 49f, 28f, accent)
        canvas.save()
        canvas.clipRect(15, 65, 345, 352)
        paint.shader = LinearGradient(0f, 65f, 0f, 341f,
            intArrayOf(0xFF162040.toInt(), accent, 0xFFFFE6AB.toInt()), null, Shader.TileMode.CLAMP)
        canvas.drawPaint(paint)
        paint.shader = null
        paint.color = Color.WHITE
        repeat(58) { canvas.drawCircle(random.nextFloat()*360, 65+random.nextFloat()*130, random.nextFloat()*2f, paint) }
        val x = 88f + random.nextFloat()*185f
        val y = 156f + random.nextFloat()*72f
        paint.color = 0x33FFF2BC
        canvas.drawCircle(x, y, 76f, paint)
        paint.color = 0xFFFFF4C7.toInt()
        canvas.drawCircle(x, y, 47f, paint)
        if (seed % 3 == 2) {
            paint.color = 0xFF2B254C.toInt()
            canvas.drawCircle(x + 11, y - 11, 43f, paint)
        }
        repeat(4) { layer ->
            val ridge = Path().apply {
                moveTo(0f, 370f)
                for (step in 0..18) {
                    val height = sin(step * 0.54f + seed + layer) * 34f + random.nextFloat()*48f
                    lineTo(step*20f, 236f + layer*33f - height)
                }
                lineTo(360f, 370f)
                close()
            }
            paint.color = Color.argb(100 + layer * 50, 8, 18, 40)
            canvas.drawPath(ridge, paint)
        }
        repeat(24) {
            val h = random.nextInt(22, 106).toFloat()
            val left = random.nextFloat() * 360
            val tree = Path().apply {
                moveTo(left, 365f - h)
                lineTo(left - h/5, 365f)
                lineTo(left + h/5, 365f)
                close()
            }
            paint.color = ink
            canvas.drawPath(tree, paint)
        }
        canvas.restore()
        label(type, 25f, 387f, 23f, accent)
        label(effect, 25f, 427f, 22f, Color.WHITE, false)
        label("S A M P L E    /    ${seed + 1}", 25f, 473f, 13f, 0xFF9EACBC.toInt())
        if (stats != null) label("$stats / $stats", 268f, 473f, 24f, Color.WHITE)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }
}
