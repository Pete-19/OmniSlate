package com.omnislate.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import java.io.File

/** Capture-only layout. Keep the entire app display at native resolution below the caption. */
internal object StoreListing {
    private val titles = mapOf(
        "01-commander" to "Play a four-player match",
        "02-combat" to "Mark blockers with arrows",
        "03-hand" to "Spread out your hand",
        "04-inspector" to "Hold to inspect a card",
        "05-studio" to "Build your deck",
        "06-customize" to "Choose your playmat"
    )

    fun save(context: Context, name: String, screen: Bitmap) {
        val portrait = screen.height > screen.width
        val width = if (portrait) 1224 else 2208
        val height = if (portrait) 2176 else 1242
        val left = (width - screen.width) / 2
        val top = height - screen.height - if (portrait) 48 else 28
        val right = left + screen.width
        val frame = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(frame)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val gold = Color.rgb(255, 205, 100)
        val blue = Color.rgb(62, 182, 236)
        paint.shader = LinearGradient(0f, 0f, width.toFloat(), height * .6f,
            Color.rgb(22, 50, 79), Color.rgb(8, 15, 29), Shader.TileMode.CLAMP)
        canvas.drawPaint(paint)
        paint.shader = null

        val centerY = if (portrait) 57 else top / 2
        val logoSize = if (portrait) 132 else 158
        paint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        paint.color = gold
        paint.textSize = if (portrait) 47f else 54f
        val brandX = if (portrait) left + 80f else right - paint.measureText("OmniSlate")
        val centerX = brandX.toInt() - if (portrait) 45 else 56
        context.getDrawable(R.drawable.ic_launcher_foreground)?.let {
            val half = logoSize / 2
            it.setBounds(centerX - half, centerY - half, centerX + half, centerY + half)
            it.draw(canvas)
        }
        canvas.drawText("OmniSlate", brandX, centerY - (paint.ascent() + paint.descent()) / 2, paint)
        paint.color = Color.WHITE
        paint.textSize = if (portrait) 80f else 76f
        val title = titles.getValue(name)
        check(left + paint.measureText(title) < (if (portrait) right else centerX - 100))
        canvas.drawText(title, left.toFloat(), (if (portrait) 142f else centerY.toFloat())
            - (paint.ascent() + paint.descent()) / 2, paint)

        paint.shader = LinearGradient(left.toFloat(), 0f, right.toFloat(), 0f, blue, gold, Shader.TileMode.CLAMP)
        canvas.drawRect(left - 2f, top - 3f, right + 2f, top + screen.height + 2f, paint)
        // Use matching pixel coordinates regardless of the emulator's logical density.
        canvas.drawBitmap(screen, null, android.graphics.Rect(left, top, right, top + screen.height), null)
        File(context.cacheDir, "listing-$name.jpg").outputStream().use {
            check(frame.compress(Bitmap.CompressFormat.JPEG, 97, it))
        }
        frame.recycle()
    }
}
