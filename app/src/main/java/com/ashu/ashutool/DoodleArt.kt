/*
 * Ashutool - root toolkit for custom ROMs
 * Copyright (C) 2026 Ashutosh Nishad
 * Telegram: @ashutosh_07x (https://t.me/ashutosh_07x)
 *
 * Free software under the GNU GPL v3.0 or later, with the attribution terms in NOTICE.
 * Keep this header and the author credit in every copy and modified version.
 */

package com.ashu.ashutool

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import java.util.Calendar
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The doodle clock, in the NeoGlass style, drawn as one picture.
 * A widget can not use the app's own fonts: the launcher inflates it with restricted resources and silently falls back to the system font.
 * So the clock is drawn here, with the bundled brush fonts and vector drawings, and shown as an image.
 * The monitor service draws it again at every change of the minute while the screen is on.
 *
 * All numbers are in design pixels. The whole clock lives in the box below, and the box is scaled to fit the widget.
 */
object DoodleArt {
    private const val BOX_X = 862f
    private const val BOX_Y = 110f
    private const val BOX_W = 208f
    private const val BOX_H = 122f

    // 1000 font units of the two digit fonts are this many design pixels
    private const val EM_DIGITS = 1000f / 14.2f
    // The caps fonts are sized in dp in the original layout, and one design pixel is 1.42 dp
    private const val MONTH_SIZE = 32f / 1.42f
    private const val DAY_SIZE = 26.6f / 1.42f
    private const val DOW_MAX = 28.5f / 1.42f
    private const val DOW_MIN = 12f / 1.42f
    private const val DOW_WIDTH = 96f / 1.42f

    // A little room between the parts, so the words never touch the digits
    private const val STICKER_DX = -3f
    private const val STICKER_DY = -1.5f
    private const val MONTH_DY = -2f
    private const val CIRCLE_DX = 2f
    private const val CIRCLE_DY = -1f
    private const val PILL_X = 903f
    private const val PILL_Y = 209.5f
    private const val PILL_TILT = -13f

    private val BLUE = 0xFF2F63C9.toInt()
    private val SKY = 0xFFB9E7FF.toInt()
    private val WHITE = 0xFFFFFFFF.toInt()

    private class Fonts(val hour: Typeface?, val min: Typeface?, val caps: Typeface?, val capsBold: Typeface?) {
        val complete: Boolean get() = hour != null && min != null && caps != null && capsBold != null
    }

    @Volatile private var cache: Fonts? = null

    private fun font(ctx: Context, id: Int): Typeface? = try { ResourcesCompat.getFont(ctx, id) } catch (_: Exception) { null }

    private fun fonts(ctx: Context): Fonts {
        cache?.let { return it }
        val f = Fonts(font(ctx, R.font.doodle_hour), font(ctx, R.font.doodle_min), font(ctx, R.font.doodle_caps), font(ctx, R.font.doodle_caps_b))
        if (f.complete) cache = f
        return f
    }

    private fun paint(tf: Typeface?, size: Float, color: Int, alpha: Float = 1f, align: Paint.Align = Paint.Align.LEFT): Paint {
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG)
        p.typeface = tf
        p.textSize = size
        p.color = color
        p.alpha = (alpha * 255f).roundToInt().coerceIn(0, 255)
        p.textAlign = align
        return p
    }

    /** One of the white vector drawings, coloured, and drawn into the box (x, y, w, h) of design pixels. [s] is the pixels per design pixel. */
    private fun drawVec(c: Canvas, ctx: Context, id: Int, x: Float, y: Float, w: Float, h: Float, s: Float, color: Int, alpha: Float) {
        val d: Drawable = ContextCompat.getDrawable(ctx, id)?.mutate() ?: return
        val pw = max(1, (w * s).roundToInt())
        val ph = max(1, (h * s).roundToInt())
        d.colorFilter = PorterDuffColorFilter(color or 0xFF000000.toInt(), PorterDuff.Mode.SRC_IN)
        d.alpha = (alpha * 255f).roundToInt().coerceIn(0, 255)
        c.save()
        c.translate(x, y)
        c.scale(w / pw, h / ph)
        d.setBounds(0, 0, pw, ph)
        d.draw(c)
        c.restore()
    }

    /**
     * The clock as a picture of [wPx] x [hPx] pixels. [fg] is the text colour of the widget look: a light colour gives the white digits
     * and pale pill of the original, a dark colour gives the same design inverted. [scale] is 1 or less and shrinks the clock.
     */
    fun render(ctx: Context, wPx: Int, hPx: Int, fg: Int, h24: Boolean, scale: Float): Bitmap {
        val w = max(48, wPx)
        val h = max(28, hPx)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val s = min(w / BOX_W, h / BOX_H) * 0.97f * scale.coerceIn(0.3f, 1f)
        c.translate((w - BOX_W * s) / 2f, (h - BOX_H * s) / 2f)
        c.scale(s, s)
        c.translate(-BOX_X, -BOX_Y)

        val f = fonts(ctx)
        val lightInk = Color.luminance(fg) > 0.5f
        val ink = if (lightInk) BLUE else WHITE
        val loc = Locale.getDefault()
        val now = Calendar.getInstance()
        val hour = now.get(Calendar.HOUR_OF_DAY)
        val shown = if (h24) hour else (if (hour % 12 == 0) 12 else hour % 12)
        val hh = String.format(Locale.ROOT, "%02d", shown)
        val mm = String.format(Locale.ROOT, "%02d", now.get(Calendar.MINUTE))
        val day = now.get(Calendar.DAY_OF_MONTH).toString()
        val month = (now.getDisplayName(Calendar.MONTH, Calendar.LONG, loc) ?: "").uppercase(loc)
        val dow = (now.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.LONG, loc) ?: "").uppercase(loc)

        // the "HAY / TODAY is" sticker with the smiley
        drawVec(c, ctx, R.drawable.w_nd_sticker, 868f + STICKER_DX, 138f + STICKER_DY, 50f, 60f, s, if (lightInk) SKY else fg, if (lightInk) 0.92f else 0.85f)

        // the time: the hour high, the minutes lower and to the right, the colon between them
        c.drawText(hh, 895.2f, 178.6f, paint(f.hour, EM_DIGITS, fg))
        val dot = paint(null, 1f, fg)
        c.drawCircle(965.8f, 133.35f, 2.25f, dot)
        c.drawCircle(965.8f, 143.5f, 2.25f, dot)
        c.drawText(mm, 967.4f, 206.0f, paint(f.min, EM_DIGITS, fg))

        // the month, ending above the date circle
        c.drawText(month, 1057f, 130.5f + MONTH_DY, paint(f.caps, MONTH_SIZE, fg, 0.6f, Paint.Align.RIGHT))

        // the date in its circle
        val cx = 1044.2f + CIRCLE_DX
        val cy = 151.9f + CIRCLE_DY
        drawVec(c, ctx, R.drawable.w_nd_circle, cx - 21f, cy - 21f, 42f, 42f, s, fg, 0.65f)
        c.drawText(day, cx, cy + 0.34f * DAY_SIZE, paint(f.capsBold, DAY_SIZE, ink, 1f, Paint.Align.CENTER))

        // the weekday in its tilted pill, the word is made smaller when it is long
        c.save()
        c.rotate(PILL_TILT, PILL_X, PILL_Y)
        drawVec(c, ctx, R.drawable.w_nd_pill, PILL_X - 48.25f, PILL_Y - 21.5f, 96.5f, 43f, s, fg, 0.65f)
        val dp = paint(f.capsBold, DOW_MAX, ink, 1f, Paint.Align.CENTER)
        val tw = dp.measureText(dow)
        if (tw > DOW_WIDTH) dp.textSize = max(DOW_MIN, DOW_MAX * DOW_WIDTH / tw)
        c.drawText(dow, PILL_X, PILL_Y + 0.34f * dp.textSize, dp)
        c.restore()
        return bmp
    }
}
