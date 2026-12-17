package com.khoryz666.waypoint

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint as Brush
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.khoryz666.waypoint.core.Days
import com.khoryz666.waypoint.core.HOUR
import com.khoryz666.waypoint.core.ui.*

/** Puts nodes from the core on an Android canvas. */
class Paint(c: Context) : Ruler {
    private val medium = Typeface.createFromAsset(c.assets, "gabarito-medium.ttf")
    private val bold = Typeface.createFromAsset(c.assets, "gabarito-bold.ttf")
    private val brush = Brush(Brush.ANTI_ALIAS_FLAG or Brush.SUBPIXEL_TEXT_FLAG)
    private val rect = RectF()
    private val clip = Path()
    private val icons = HashMap<Icon, Path>()

    override fun width(text: String, size: Float, bold: Boolean): Float {
        brush.typeface = if (bold) this.bold else medium
        brush.textSize = size
        return brush.measureText(text)
    }

    fun draw(canvas: Canvas, n: Node) {
        when (n) {
            is Box -> {
                brush.color = n.color
                rect.set(n.x, n.y, n.x + n.w, n.y + n.h)
                canvas.drawRoundRect(rect, n.r, n.r, brush)
            }
            is Strip -> {
                clip.rewind()
                rect.set(n.x, n.y, n.x + n.w, n.y + n.h)
                clip.addRoundRect(rect, n.r, n.r, Path.Direction.CW)
                canvas.save()
                canvas.clipPath(clip)
                var at = 0f
                for ((share, color) in n.parts) {
                    brush.color = color
                    if (n.down) canvas.drawRect(n.x, n.y + at * n.h, n.x + n.w, n.y + (at + share) * n.h + .5f, brush)
                    else canvas.drawRect(n.x + at * n.w, n.y, n.x + (at + share) * n.w + .5f, n.y + n.h, brush)
                    at += share
                }
                canvas.restore()
            }
            is Words -> {
                val w = if (n.align == Align.LEFT) 0f else width(n.text, n.size, n.bold)
                brush.typeface = if (n.bold) bold else medium
                brush.textSize = n.size
                brush.color = n.color
                val x = when (n.align) { Align.LEFT -> n.x; Align.CENTER -> n.x - w / 2; Align.RIGHT -> n.x - w }
                canvas.drawText(n.text, x, n.y + n.size * .35f, brush)
            }
            is Glyph -> {
                brush.color = n.color
                canvas.save()
                canvas.translate(n.x, n.y)
                canvas.scale(n.size / n.icon.size, n.size / n.icon.size)
                canvas.drawPath(icons.getOrPut(n.icon) { path(n.icon) }, brush)
                canvas.restore()
            }
        }
    }

    private fun path(icon: Icon) = Path().apply {
        fillType = Path.FillType.EVEN_ODD
        val t = icon.path.split(' ').iterator()
        fun f() = t.next().toFloat()
        while (t.hasNext()) when (t.next()) {
            "M" -> moveTo(f(), f())
            "L" -> lineTo(f(), f())
            "C" -> cubicTo(f(), f(), f(), f(), f(), f())
            else -> close()
        }
    }

    companion object {
        fun look(c: Context) = Look(c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES)

        /** Today as a picture, for widgets and the notification. */
        fun strip(c: Context, days: Days, w: Int, h: Int, r: Float): Bitmap {
            val look = look(c)
            val from = days.start(days.today)
            val span = maxOf(24 * HOUR, days.now - from).toFloat()
            val blocks = days.blocks(days.today)
            val parts = blocks.map { it.length / span to look.of(it.kind, it.timed) } + (1 - blocks.sumOf { it.length } / span to look.empty)
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            Paint(c).draw(Canvas(bitmap), Strip(0f, 0f, w.toFloat(), h.toFloat(), r, parts))
            return bitmap
        }
    }
}
