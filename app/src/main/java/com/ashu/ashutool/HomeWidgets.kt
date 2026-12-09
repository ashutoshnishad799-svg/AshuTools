/*
 * Ashutool - root toolkit for custom ROMs
 * Copyright (C) 2026 Ashutosh Nishad
 * Telegram: @ashutosh_07x (https://t.me/ashutosh_07x)
 *
 * Free software under the GNU GPL v3.0 or later, with the attribution terms in NOTICE.
 * Keep this header and the author credit in every copy and modified version.
 */

package com.ashu.ashutool

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.BatteryManager
import android.os.SystemClock
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.text.format.DateFormat
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import java.io.File
import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

/** One quick action: the same list feeds the tools widgets and the buttons of the live notification. */
class QAction(val key: String, val icon: Int, val tint: Int, val label: String)

/**
 * The home screen widgets. They are plain RemoteViews, so nothing runs in the background for them: the clocks are drawn by
 * the launcher, the calendar is redrawn when the date changes, and the stats widgets are refreshed by the monitor service at
 * most every 30 seconds while the screen is on, and only when such a widget is on the home screen.
 * Every widget keeps its own look, see [WidgetConfigActivity].
 */
object HomeWidgets {
    val POOL = listOf(
        QAction("ram", R.drawable.ic_w_bolt, 0xFFFFC107.toInt(), "Clean RAM"),
        QAction("net", R.drawable.ic_w_signal, 0xFF4ADE80.toInt(), "5G / 4G"),
        QAction("touch", R.drawable.ic_tile_touch, 0xFF38BDF8.toInt(), "Touches"),
        QAction("cpu", R.drawable.ic_tile_cpu, 0xFFFF8A3D.toInt(), "CPU"),
        QAction("vol", R.drawable.ic_w_vol, 0xFFB388FF.toInt(), "Volume"),
        QAction("screenoff", R.drawable.ic_tile_screenoff, 0xFFF472B6.toInt(), "Screen off"),
        QAction("torch", R.drawable.ic_tile_torch, 0xFFFBBF24.toInt(), "Torch"),
        QAction("rotate", R.drawable.ic_tile_rotate, 0xFF34D399.toInt(), "Rotate"),
        QAction("app", R.drawable.ic_w_gear, 0xFF6EA8FF.toInt(), "Ashutool")
    )

    private val DEFAULT_SLOTS = listOf("ram", "net", "touch", "cpu", "vol", "app")

    fun action(key: String): QAction? = POOL.firstOrNull { it.key == key }

    /** City name to time zone, for the world clock. */
    val ZONES = listOf(
        "UTC" to "UTC", "London" to "Europe/London", "Paris" to "Europe/Paris", "Dubai" to "Asia/Dubai",
        "Delhi" to "Asia/Kolkata", "Singapore" to "Asia/Singapore", "Tokyo" to "Asia/Tokyo",
        "Sydney" to "Australia/Sydney", "New York" to "America/New_York", "Los Angeles" to "America/Los_Angeles"
    )

    private val kinds: List<Pair<String, Class<out AppWidgetProvider>>> = listOf(
        "bold" to ClockBoldWidget::class.java,
        "classic" to ClockClassicWidget::class.java,
        "wide" to ClockWideWidget::class.java,
        "digital" to ClockDigitalWidget::class.java,
        "stack" to ClockStackWidget::class.java,
        "serif" to ClockSerifWidget::class.java,
        "weekday" to WeekdayWidget::class.java,
        "date" to ClockDateWidget::class.java,
        "compact" to DateCompactWidget::class.java,
        "calendar" to CalendarWidget::class.java,
        "world" to ClockWorldWidget::class.java,
        "stats" to StatsWidget::class.java,
        "battery" to BatteryWidget::class.java,
        "cpu" to CpuWidget::class.java,
        "ram" to RamWidget::class.java,
        "tools" to ToolsWidget::class.java,
        "toolsbar" to ToolsBarWidget::class.java,
        "glassclock" to GlassClockWidget::class.java,
        "doodle" to DoodleClockWidget::class.java,
        "weather" to WeatherWidget::class.java,
        "music" to MusicWidget::class.java,
        "tilt" to TiltClockWidget::class.java,
        "batteryglass" to BatteryGlassWidget::class.java,
        "screenoff" to ScreenOffWidget::class.java,
        "torch" to TorchWidget::class.java,
        "rotate" to RotateWidget::class.java,
        "boost" to BoostWidget::class.java,
        "quote" to QuoteWidget::class.java,
        "photo" to PhotoWidget::class.java
    )

    fun kindOf(ctx: Context, id: Int): String? = try {
        val name = AppWidgetManager.getInstance(ctx.applicationContext).getAppWidgetInfo(id)?.provider?.className
        kinds.firstOrNull { it.second.name == name }?.first
    } catch (e: Exception) { null }

    // ---- the look of one widget

    const val BG_SOLID = 0
    const val BG_GLASS = 1
    const val BG_CLEAR = 2
    const val BG_GRADIENT = 3
    const val BG_RAINBOW = 4

    class Style(val bg: Int, val color: Int, val text: Int)

    fun style(ctx: Context, id: Int): Style =
        Style(LockStore.int(ctx, "w${id}_bg", BG_GLASS), LockStore.int(ctx, "w${id}_th", 0), LockStore.int(ctx, "w${id}_tx", 0))

    fun setStyle(ctx: Context, id: Int, bg: Int, color: Int, text: Int) {
        LockStore.setInt(ctx, "w${id}_bg", bg)
        LockStore.setInt(ctx, "w${id}_th", color)
        LockStore.setInt(ctx, "w${id}_tx", text)
    }

    fun forget(ctx: Context, ids: IntArray) {
        for (id in ids) {
            LockStore.remove(ctx, "w${id}_bg", "w${id}_th", "w${id}_tx", "w${id}_sec", "w${id}_num", "w${id}_q", "w${id}_qa")
            try { photoFile(ctx, id).delete() } catch (_: Exception) {}
        }
    }

    private val WHITE = 0xFFFFFFFF.toInt()

    private class Look(val fg: Int, val dim: Int, val accent: Int)

    private val LIGHT_TEXT = Look(WHITE, 0xCCFFFFFF.toInt(), 0xFF22D3EE.toInt())
    private val DARK_TEXT = Look(0xFF101418.toInt(), 0xFF4B5560.toInt(), 0xFF0E7490.toInt())

    private fun skin(ctx: Context, v: RemoteViews, id: Int, main: IntArray, dim: IntArray = IntArray(0), accent: IntArray = IntArray(0)): Look {
        val st = style(ctx, id)
        v.setViewVisibility(R.id.w_flip, if (st.bg == BG_RAINBOW) View.VISIBLE else View.GONE)
        var bgColor = 0
        var alpha = 255
        var res = R.drawable.w_bg
        var look = LIGHT_TEXT
        when (st.bg) {
            BG_SOLID -> when (st.color) {
                1 -> { bgColor = 0xFFF4F6F8.toInt(); look = DARK_TEXT }
                2 -> { bgColor = 0xFF2DE2C0.toInt(); look = Look(0xFF06201A.toInt(), 0xFF2A5A50.toInt(), 0xFF0B3B33.toInt()) }
                else -> { bgColor = 0xFF11161B.toInt(); look = Look(WHITE, 0xFFA8B3BD.toInt(), 0xFF22D3EE.toInt()) }
            }
            BG_GLASS -> {
                // Liquid glass: a soft body, a bright sheen and a thin rim, drawn by the glass drawables
                res = when (st.color) { 1 -> R.drawable.w_glass_s; 2 -> R.drawable.w_glass_l; 3 -> R.drawable.w_glass_t; else -> R.drawable.w_glass_c }
                alpha = LockStore.int(ctx, "w_alpha", 100).coerceIn(30, 100) * 255 / 100
                if (st.color == 2) look = DARK_TEXT
            }
            BG_CLEAR -> { alpha = 0; if (st.text == 1) look = DARK_TEXT }
            BG_GRADIENT -> res = R.drawable.w_g0
            else -> alpha = 0
        }
        v.setImageViewResource(R.id.w_bg, res)
        v.setInt(R.id.w_bg, "setColorFilter", bgColor)
        v.setInt(R.id.w_bg, "setImageAlpha", alpha)
        for (i in main) v.setTextColor(i, look.fg)
        for (i in dim) v.setTextColor(i, look.dim)
        for (i in accent) v.setTextColor(i, look.accent)
        return look
    }

    private fun size(v: RemoteViews, ctx: Context, id: Int, sp: Float) {
        val k = LockStore.int(ctx, "w_scale", 100).coerceIn(70, 150) / 100f
        v.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, sp * k)
    }

    /** w_hour: 0 like the phone, 1 twelve hour, 2 twenty-four hour. */
    private fun h24(ctx: Context): Boolean = when (LockStore.int(ctx, "w_hour", 0)) {
        1 -> false
        2 -> true
        else -> DateFormat.is24HourFormat(ctx)
    }

    private fun timeFmt(ctx: Context, seconds: Boolean, ampm: Boolean = false): String {
        val base = if (h24(ctx)) "HH:mm" else if (ampm) "h:mm a" else "h:mm"
        return if (seconds) base.replace("mm", "mm:ss") else base
    }

    private fun setFmt(v: RemoteViews, id: Int, f: String) {
        v.setCharSequence(id, "setFormat12Hour", f)
        v.setCharSequence(id, "setFormat24Hour", f)
    }

    private fun flags() = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    private fun clockPi(ctx: Context): PendingIntent =
        PendingIntent.getActivity(ctx, 9001, Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags())

    private fun calendarPi(ctx: Context): PendingIntent {
        val uri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build()
        return PendingIntent.getActivity(ctx, 9003, Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags())
    }

    /** Opens Ashutool, on a page when one is given, so the CPU widget opens the CPU page. */
    private fun appPi(ctx: Context, page: P? = null): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (page != null) i.putExtra("page", page.name)
        return PendingIntent.getActivity(ctx, 9100 + (page?.ordinal ?: 0), i, flags())
    }

    /** The tap of a tool: a broadcast to our own receiver. "app" just opens Ashutool. */
    fun actionPi(ctx: Context, key: String): PendingIntent {
        if (key == "app") return appPi(ctx)
        val i = Intent(ctx, WidgetActionReceiver::class.java).setAction("com.ashu.ashutool.QUICK.$key").putExtra("a", key)
        return PendingIntent.getBroadcast(ctx, ("act_$key").hashCode(), i, flags())
    }

    // ---- the widgets

    fun views(ctx: Context, kind: String, id: Int): RemoteViews = when (kind) {
        "bold" -> analog(ctx, id, R.layout.w_clock_bold, true)
        "classic" -> analog(ctx, id, R.layout.w_clock_classic, true)
        "wide" -> wide(ctx, id)
        "digital" -> bigTime(ctx, id, R.layout.w_clock_digital, 78f)
        "serif" -> bigTime(ctx, id, R.layout.w_clock_serif, 66f)
        "stack" -> stack(ctx, id)
        "weekday" -> weekday(ctx, id)
        "date" -> dateCard(ctx, id)
        "compact" -> compact(ctx, id)
        "calendar" -> calendar(ctx, id)
        "world" -> world(ctx, id)
        "stats" -> stats(ctx, id)
        "battery", "cpu", "ram" -> meter(ctx, id, kind)
        "tools" -> tools(ctx, id, R.layout.w_tools, 6)
        "toolsbar" -> tools(ctx, id, R.layout.w_tools_bar, 4)
        "glassclock" -> glassClock(ctx, id)
        "doodle" -> doodleClock(ctx, id)
        "weather" -> weatherW(ctx, id)
        "music" -> musicW(ctx, id)
        "tilt" -> tiltClock(ctx, id)
        "batteryglass" -> batteryGlass(ctx, id)
        "screenoff", "torch", "rotate" -> single(ctx, id, kind)
        "boost" -> single(ctx, id, "ram")
        "quote" -> quote(ctx, id)
        else -> photo(ctx, id)
    }

    // ---- glass clock, doodle clock, weather and music

    private fun glassClock(ctx: Context, id: Int): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_glass_clock)
        skin(ctx, v, id, intArrayOf(R.id.w_time, R.id.w_dow), intArrayOf(R.id.w_date))
        setFmt(v, R.id.w_time, if (h24(ctx)) "HH:mm" else "hh:mm")
        size(v, ctx, R.id.w_time, 60f)
        size(v, ctx, R.id.w_dow, 18f)
        size(v, ctx, R.id.w_date, 16f)
        v.setOnClickPendingIntent(R.id.w_bg, clockPi(ctx))
        return v
    }

    // Colours of the doodle clock: the blue inside the pale pill and circle, and the pale sky blue of the "HAY" sticker
    private val DOODLE_BLUE = 0xFF2F63C9.toInt()
    private val DOODLE_SKY = 0xFFB9E7FF.toInt()

    /** Colours an image view and sets how opaque it is. The doodle drawables are drawn white, so the colour replaces it. */
    private fun tintImage(v: RemoteViews, id: Int, color: Int, alpha: Float) {
        v.setInt(id, "setColorFilter", color or 0xFF000000.toInt())
        v.setInt(id, "setImageAlpha", (alpha * 255f).toInt().coerceIn(0, 255))
    }

    private fun withAlpha(color: Int, alpha: Float): Int =
        ((alpha * 255f).toInt().coerceIn(0, 255) shl 24) or (color and 0x00FFFFFF)

    /**
     * The hand-drawn doodle clock in the NeoGlass style: brush digits, a "HAY / TODAY is" sticker, the weekday in a tilted pill
     * and the date in a circle. Digits, month, weekday and date are drawn by the launcher with the bundled brush fonts
     * (doodle_hour, doodle_min, doodle_caps), so the time keeps running with nothing in the background.
     * Light text gives the white digits and pale pill of the original design, dark text gives the same design inverted.
     */
    private fun doodleClock(ctx: Context, id: Int): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_clock_doodle)
        val look = skin(ctx, v, id, intArrayOf(R.id.w_hh, R.id.w_mm))
        val fg = look.fg
        val lightInk = android.graphics.Color.luminance(fg) > 0.5f
        val ink = if (lightInk) DOODLE_BLUE else WHITE
        v.setTextColor(R.id.w_month, withAlpha(fg, 0.6f))
        v.setTextColor(R.id.w_day, ink)
        v.setTextColor(R.id.w_dow, ink)
        tintImage(v, R.id.w_nd_dots, fg, 1f)
        tintImage(v, R.id.w_nd_sticker, if (lightInk) DOODLE_SKY else fg, if (lightInk) 0.92f else 0.85f)
        tintImage(v, R.id.w_nd_pill, fg, 0.65f)
        tintImage(v, R.id.w_nd_circle, fg, 0.65f)
        setFmt(v, R.id.w_hh, if (h24(ctx)) "HH" else "hh")
        v.setOnClickPendingIntent(R.id.w_bg, clockPi(ctx))
        return v
    }

    private fun tiltClock(ctx: Context, id: Int): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_clock_tilt)
        skin(ctx, v, id, intArrayOf(R.id.w_time, R.id.w_month, R.id.w_day))
        setFmt(v, R.id.w_time, if (h24(ctx)) "HH:mm" else "h:mm")
        size(v, ctx, R.id.w_time, 76f)
        v.setOnClickPendingIntent(R.id.w_bg, clockPi(ctx))
        return v
    }

    /** Battery percent, and how long until it is full (or how long it will last). */
    private fun batteryGlass(ctx: Context, id: Int): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_battery_glass)
        skin(ctx, v, id, intArrayOf(R.id.w_pct, R.id.w_unit, R.id.w_sub))
        val s = Monitor.snap.value
        val b = s.batt
        val r = s.ratePh
        fun span(h: Float): String {
            val m = (h * 60f).toInt().coerceAtLeast(1)
            return if (m >= 60) "${m / 60}h ${"%02d".format(m % 60)}m" else "$m mins"
        }
        val sub = when {
            b.level >= 100 && b.plugged != "-" -> "Fully charged"
            b.charging && r != null && r > 0.5f -> span((100 - b.level) / r) + " until fully charged"
            b.charging -> "Charging"
            r != null && r < -0.05f -> span(b.level / -r) + " of battery left"
            else -> "On battery"
        }
        v.setTextViewText(R.id.w_pct, b.level.toString())
        v.setTextViewText(R.id.w_sub, sub)
        v.setViewVisibility(R.id.w_bolt, if (b.charging) android.view.View.VISIBLE else android.view.View.GONE)
        v.setOnClickPendingIntent(R.id.w_bg, appPi(ctx, P.BATTERY))
        return v
    }

    private fun weatherW(ctx: Context, id: Int): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_weather)
        skin(ctx, v, id, intArrayOf(R.id.w_temp, R.id.w_place, R.id.w_cond))
        val on = Weather.enabled(ctx)
        val n = if (on) Weather.cached(ctx) else null
        if (n != null) {
            v.setImageViewResource(R.id.w_wicon, Weather.icon(n.code, n.day))
            v.setTextViewText(R.id.w_temp, "${n.temp}\u00B0")
            v.setTextViewText(R.id.w_cond, Weather.text(n.code, n.day))
            v.setTextViewText(R.id.w_place, if (n.place.isEmpty()) "My place" else n.place)
        } else {
            v.setImageViewResource(R.id.w_wicon, R.drawable.wx_cloud)
            v.setTextViewText(R.id.w_temp, "--\u00B0")
            v.setTextViewText(R.id.w_cond, if (!on) "Weather is off" else if (!Weather.hasPlace(ctx)) "Choose a place" else "Loading")
            v.setTextViewText(R.id.w_place, if (!on) "Tap to set it up" else if (!Weather.hasPlace(ctx)) "Tap to choose" else Weather.place(ctx))
        }
        size(v, ctx, R.id.w_temp, 38f)
        v.setOnClickPendingIntent(R.id.w_bg, appPi(ctx, P.WIDGETS))
        return v
    }

    private fun mmss(ms: Long): String {
        val t = (ms / 1000L).coerceAtLeast(0L)
        return "%02d:%02d".format(t / 60L, t % 60L)
    }

    private fun musicW(ctx: Context, id: Int): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_music)
        val look = skin(ctx, v, id, intArrayOf(R.id.w_title, R.id.w_t0, R.id.w_t1), intArrayOf(R.id.w_artist))
        val on = LockStore.bool(ctx, "mw_on", false)
        val has = on && MusicWatcher.has
        if (!on) {
            v.setTextViewText(R.id.w_title, "Music is off")
            v.setTextViewText(R.id.w_artist, "Tap to turn it on")
            v.setOnClickPendingIntent(R.id.w_bg, appPi(ctx, P.WIDGETS))
        } else {
            v.setTextViewText(R.id.w_title, if (has) MusicWatcher.title else "Nothing is playing")
            v.setTextViewText(R.id.w_artist, if (has) MusicWatcher.artist else "Start a song in any music app")
        }
        val art = MusicWatcher.art
        if (has && art != null) v.setImageViewBitmap(R.id.w_art, art) else v.setImageViewResource(R.id.w_art, R.drawable.w_art_ph)
        val dur = MusicWatcher.dur
        val pos = MusicWatcher.position()
        v.setProgressBar(R.id.w_prog, 1000, if (has && dur > 0L) (pos * 1000L / dur).toInt().coerceIn(0, 1000) else 0, false)
        v.setTextViewText(R.id.w_t0, if (has) mmss(pos) else "")
        v.setTextViewText(R.id.w_t1, if (has && dur > 0L) mmss(dur) else "")
        v.setImageViewResource(R.id.w_play, if (has && MusicWatcher.playing) R.drawable.ic_m_pause else R.drawable.ic_m_play)
        for (i in intArrayOf(R.id.w_prev, R.id.w_play, R.id.w_next)) v.setInt(i, "setColorFilter", look.fg)
        v.setOnClickPendingIntent(R.id.w_prev, actionPi(ctx, "m_prev"))
        v.setOnClickPendingIntent(R.id.w_play, actionPi(ctx, "m_play"))
        v.setOnClickPendingIntent(R.id.w_next, actionPi(ctx, "m_next"))
        return v
    }

    /** Draws only the widgets of these kinds again. */
    fun pushKinds(ctx: Context, only: List<String>) = push(ctx, only)

    private fun sec(ctx: Context, id: Int) = LockStore.bool(ctx, "w${id}_sec", false)

    private fun bigTime(ctx: Context, id: Int, layout: Int, sp: Float): RemoteViews {
        val v = RemoteViews(ctx.packageName, layout)
        skin(ctx, v, id, intArrayOf(R.id.w_time), intArrayOf(R.id.w_date))
        val s = sec(ctx, id)
        setFmt(v, R.id.w_time, timeFmt(ctx, s))
        size(v, ctx, R.id.w_time, if (s) sp * 0.78f else sp)
        size(v, ctx, R.id.w_date, 14f)
        v.setOnClickPendingIntent(R.id.w_bg, clockPi(ctx))
        return v
    }

    private val A_IDS = intArrayOf(
        R.id.w_a_000, R.id.w_a_001, R.id.w_a_010, R.id.w_a_011, R.id.w_a_100, R.id.w_a_101, R.id.w_a_110, R.id.w_a_111
    )

    /** Shows exactly one of the clock views: numbers or not, seconds hand or not, white or dark. */
    private fun pickAnalog(ctx: Context, v: RemoteViews, id: Int, look: Look, hasNums: Boolean) {
        val dark = look.fg != WHITE
        val s = LockStore.bool(ctx, "w${id}_sec", true)
        val n = hasNums && LockStore.bool(ctx, "w${id}_num", true)
        val count = if (hasNums) 8 else 4
        for (i in 0 until count) {
            val vn = (i shr 2) and 1 == 1
            val vs = (i shr 1) and 1 == 1
            val vd = i and 1 == 1
            val show = vn == n && vs == s && vd == dark
            v.setViewVisibility(A_IDS[i], if (show) View.VISIBLE else View.GONE)
        }
    }

    private fun analog(ctx: Context, id: Int, layout: Int, hasNums: Boolean): RemoteViews {
        val v = RemoteViews(ctx.packageName, layout)
        val look = skin(ctx, v, id, IntArray(0))
        pickAnalog(ctx, v, id, look, hasNums)
        v.setOnClickPendingIntent(R.id.w_bg, clockPi(ctx))
        return v
    }

    private fun wide(ctx: Context, id: Int): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_clock_wide)
        val look = skin(ctx, v, id, intArrayOf(R.id.w_hh, R.id.w_mm))
        pickAnalog(ctx, v, id, look, false)
        setFmt(v, R.id.w_hh, if (h24(ctx)) "HH" else "h")
        setFmt(v, R.id.w_mm, "mm")
        size(v, ctx, R.id.w_hh, 62f)
        size(v, ctx, R.id.w_mm, 62f)
        v.setOnClickPendingIntent(R.id.w_bg, clockPi(ctx))
        return v
    }

    private fun stack(ctx: Context, id: Int): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_clock_stack)
        skin(ctx, v, id, intArrayOf(R.id.w_hh), intArrayOf(R.id.w_date), intArrayOf(R.id.w_mm))
        setFmt(v, R.id.w_hh, if (h24(ctx)) "HH" else "hh")
        setFmt(v, R.id.w_mm, "mm")
        size(v, ctx, R.id.w_hh, 84f)
        size(v, ctx, R.id.w_mm, 84f)
        size(v, ctx, R.id.w_date, 12f)
        v.setOnClickPendingIntent(R.id.w_bg, clockPi(ctx))
        return v
    }

    private fun weekday(ctx: Context, id: Int): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_weekday)
        skin(ctx, v, id, intArrayOf(R.id.w_dow), intArrayOf(R.id.w_date))
        size(v, ctx, R.id.w_dow, 30f)
        size(v, ctx, R.id.w_date, 13f)
        v.setOnClickPendingIntent(R.id.w_bg, calendarPi(ctx))
        return v
    }

    private fun compact(ctx: Context, id: Int): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_date_compact)
        skin(ctx, v, id, intArrayOf(R.id.w_day), intArrayOf(R.id.w_dow, R.id.w_mon))
        size(v, ctx, R.id.w_day, 68f)
        size(v, ctx, R.id.w_dow, 17f)
        size(v, ctx, R.id.w_mon, 16f)
        v.setOnClickPendingIntent(R.id.w_bg, calendarPi(ctx))
        return v
    }

    private fun dateCard(ctx: Context, id: Int): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_clock_date)
        skin(ctx, v, id, intArrayOf(R.id.w_dow), intArrayOf(R.id.w_time), intArrayOf(R.id.w_month))
        setFmt(v, R.id.w_time, timeFmt(ctx, false))
        size(v, ctx, R.id.w_dow, 32f)
        size(v, ctx, R.id.w_month, 18f)
        size(v, ctx, R.id.w_time, 20f)
        v.setOnClickPendingIntent(R.id.w_bg, calendarPi(ctx))
        return v
    }

    // ---- calendar: this month, today marked. Arrows move the month, a new day brings it back.

    private val CELLS = intArrayOf(
        R.id.w_c0, R.id.w_c1, R.id.w_c2, R.id.w_c3, R.id.w_c4, R.id.w_c5, R.id.w_c6, R.id.w_c7, R.id.w_c8, R.id.w_c9, R.id.w_c10, R.id.w_c11, R.id.w_c12, R.id.w_c13,
        R.id.w_c14, R.id.w_c15, R.id.w_c16, R.id.w_c17, R.id.w_c18, R.id.w_c19, R.id.w_c20, R.id.w_c21, R.id.w_c22, R.id.w_c23, R.id.w_c24, R.id.w_c25, R.id.w_c26, R.id.w_c27,
        R.id.w_c28, R.id.w_c29, R.id.w_c30, R.id.w_c31, R.id.w_c32, R.id.w_c33, R.id.w_c34, R.id.w_c35, R.id.w_c36, R.id.w_c37, R.id.w_c38, R.id.w_c39, R.id.w_c40, R.id.w_c41
    )
    private val HEADS = intArrayOf(R.id.w_wd0, R.id.w_wd1, R.id.w_wd2, R.id.w_wd3, R.id.w_wd4, R.id.w_wd5, R.id.w_wd6)

    fun calendarStep(ctx: Context, by: Int) {
        LockStore.setInt(ctx, "w_calofs", if (by == 0) 0 else LockStore.int(ctx, "w_calofs", 0) + by)
        push(ctx, listOf("calendar"))
    }

    private fun calendar(ctx: Context, id: Int): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_calendar)
        val look = skin(ctx, v, id, CELLS + intArrayOf(R.id.w_title), HEADS)
        val ofs = LockStore.int(ctx, "w_calofs", 0)
        val now = Calendar.getInstance()
        val cal = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1); add(Calendar.MONTH, ofs) }
        val first = cal.firstDayOfWeek
        val lead = (cal.get(Calendar.DAY_OF_WEEK) - first + 7) % 7
        val days = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val sameMonth = now.get(Calendar.YEAR) == cal.get(Calendar.YEAR) && now.get(Calendar.MONTH) == cal.get(Calendar.MONTH)
        for (i in 0 until 42) {
            val d = i - lead + 1
            val inMonth = d in 1..days
            v.setTextViewText(CELLS[i], if (inMonth) d.toString() else "")
            v.setInt(CELLS[i], "setBackgroundResource", if (inMonth && sameMonth && d == now.get(Calendar.DAY_OF_MONTH)) R.drawable.w_today else 0)
        }
        val names = DateFormatSymbols.getInstance().shortWeekdays
        for (c in 0..6) {
            val day = (first - 1 + c) % 7 + 1
            v.setTextViewText(HEADS[c], names[day].take(1).uppercase())
        }
        v.setTextViewText(R.id.w_title, SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(cal.time).uppercase())
        v.setInt(R.id.w_prev, "setColorFilter", look.fg)
        v.setInt(R.id.w_next, "setColorFilter", look.fg)
        v.setOnClickPendingIntent(R.id.w_prev, actionPi(ctx, "calprev"))
        v.setOnClickPendingIntent(R.id.w_next, actionPi(ctx, "calnext"))
        v.setOnClickPendingIntent(R.id.w_title, actionPi(ctx, "caltoday"))
        v.setOnClickPendingIntent(R.id.w_bg, calendarPi(ctx))
        return v
    }

    fun refreshKind(ctx: Context, kind: String) = push(ctx, listOf(kind))

    // ---- world clock

    fun zoneId(ctx: Context, slot: Int): String =
        LockStore.str(ctx, "w_z$slot", if (slot == 1) "Europe/London" else "America/New_York")

    private fun zoneName(zone: String): String = ZONES.firstOrNull { it.second == zone }?.first ?: zone.substringAfter('/').replace('_', ' ')

    private fun world(ctx: Context, id: Int): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_clock_world)
        val names = intArrayOf(R.id.w_n0, R.id.w_n1, R.id.w_n2)
        val times = intArrayOf(R.id.w_t0, R.id.w_t1, R.id.w_t2)
        skin(ctx, v, id, times, names)
        val f = timeFmt(ctx, false, true)
        v.setTextViewText(R.id.w_n0, TimeZone.getDefault().id.substringAfter('/').replace('_', ' '))
        for (i in 1..2) {
            val z = zoneId(ctx, i)
            v.setTextViewText(names[i], zoneName(z))
            v.setString(times[i], "setTimeZone", z)
        }
        for (i in 0..2) {
            setFmt(v, times[i], f)
            size(v, ctx, times[i], 22f)
            size(v, ctx, names[i], 15f)
        }
        v.setOnClickPendingIntent(R.id.w_bg, clockPi(ctx))
        return v
    }

    // ---- stats and meters

    private fun gb(mb: Long): String = String.format(Locale.US, "%.1f GB", mb / 1024f)

    private fun levelNow(ctx: Context): Int = try {
        val bi = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val lv = bi?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val sc = (bi?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100).coerceAtLeast(1)
        if (lv < 0) 0 else lv * 100 / sc
    } catch (e: Exception) { 0 }

    private fun stats(ctx: Context, id: Int): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_stats)
        val rows = intArrayOf(R.id.w_l1, R.id.w_l2, R.id.w_l3)
        skin(ctx, v, id, rows)
        val s = Monitor.snap.value
        val b = s.batt
        val level = if (b.level > 0) b.level else levelNow(ctx)
        val ct = if (s.cpuTemp > 0f) " \u00B7 ${s.cpuTemp.toInt()}\u00B0C" else ""
        v.setTextViewText(R.id.w_l1, "CPU ${s.cpu.toInt()}%$ct")
        v.setProgressBar(R.id.w_p1, 100, s.cpu.toInt().coerceIn(0, 100), false)
        v.setTextViewText(R.id.w_l2, if (s.ramTotalMb > 0L) "RAM ${s.ramPct.toInt()}% \u00B7 ${gb(s.ramUsedMb)} / ${gb(s.ramTotalMb)}" else "RAM")
        v.setProgressBar(R.id.w_p2, 100, s.ramPct.toInt().coerceIn(0, 100), false)
        val bt = if (b.tempC > 0f) " \u00B7 ${b.tempC.toInt()}\u00B0C" else ""
        v.setTextViewText(R.id.w_l3, "Battery $level%$bt" + if (b.charging) " \u00B7 charging" else "")
        v.setProgressBar(R.id.w_p3, 100, level.coerceIn(0, 100), false)
        for (r in rows) size(v, ctx, r, 14f)
        v.setOnClickPendingIntent(R.id.w_bg, appPi(ctx, P.CPU))
        return v
    }

    /** Battery, CPU and RAM. Each has its own layout and opens its own page in the app. */
    private fun meter(ctx: Context, id: Int, kind: String): RemoteViews {
        val layout = when (kind) { "cpu" -> R.layout.w_cpu; "ram" -> R.layout.w_ram; else -> R.layout.w_battery }
        val v = RemoteViews(ctx.packageName, layout)
        skin(ctx, v, id, intArrayOf(R.id.w_big), intArrayOf(R.id.w_sub, R.id.w_sub2))
        val s = Monitor.snap.value
        val b = s.batt
        val big: String
        val sub: String
        val sub2: String
        val pct: Int
        val page: P
        when (kind) {
            "cpu" -> {
                val online = s.cores.filter { it.online }
                val top = online.maxOfOrNull { it.khz } ?: 0
                pct = s.cpu.toInt().coerceIn(0, 100)
                big = "$pct%"
                sub = if (s.cpuTemp > 0f) "${s.cpuTemp.toInt()}\u00B0C" else "CPU"
                sub2 = if (online.isNotEmpty()) "${online.size} cores" + (if (top > 0) String.format(Locale.US, " \u00B7 %.1f GHz", top / 1_000_000f) else "") else ""
                page = P.CPU
            }
            "ram" -> {
                pct = s.ramPct.toInt().coerceIn(0, 100)
                big = "$pct%"
                sub = if (s.ramTotalMb > 0L) "${gb(s.ramUsedMb)} / ${gb(s.ramTotalMb)}" else "RAM"
                sub2 = if (s.ramTotalMb > 0L) gb((s.ramTotalMb - s.ramUsedMb).coerceAtLeast(0L)) + " free" else ""
                page = P.MEMORY
            }
            else -> {
                val level = if (b.level > 0) b.level else levelNow(ctx)
                pct = level.coerceIn(0, 100)
                big = "$level%"
                sub = if (b.charging) "Charging" else "On battery"
                val cur = if (b.ma != 0) "${abs(b.ma)} mA" else ""
                val temp = if (b.tempC > 0f) "${b.tempC.toInt()}\u00B0C" else ""
                sub2 = listOf(temp, cur).filter { it.isNotEmpty() }.joinToString(" \u00B7 ")
                page = P.BATTERY
            }
        }
        v.setTextViewText(R.id.w_big, big)
        v.setTextViewText(R.id.w_sub, sub)
        v.setTextViewText(R.id.w_sub2, sub2)
        v.setProgressBar(R.id.w_bar, 100, pct, false)
        size(v, ctx, R.id.w_big, 40f)
        size(v, ctx, R.id.w_sub, 14f)
        size(v, ctx, R.id.w_sub2, 12f)
        v.setOnClickPendingIntent(R.id.w_bg, appPi(ctx, page))
        return v
    }

    // ---- tools, with a state: a button lights up while its tool is on, and says what it is doing

    private val flash = HashMap<String, String>()
    private val forced = HashMap<String, Boolean>()

    @Synchronized fun setFlash(key: String, text: String?) { if (text == null) flash.remove(key) else flash[key] = text }
    @Synchronized fun force(key: String, on: Boolean?) { if (on == null) forced.remove(key) else forced[key] = on }
    @Synchronized private fun flashOf(key: String): String? = flash[key]
    @Synchronized private fun forcedOf(key: String): Boolean? = forced[key]

    fun stateOf(ctx: Context, key: String): Boolean? {
        forcedOf(key)?.let { return it }
        return try {
            when (key) {
                "touch" -> Toggles.touches(ctx)
                "cpu" -> CpuOv.on(ctx)
                "net" -> NetMode.known(ctx)
                "torch" -> { Torch.init(ctx); Torch.on }
                "rotate" -> RotateCtl.on(ctx)
                else -> null
            }
        } catch (e: Exception) { null }
    }

    /** A widget with one big button: screen off, torch, rotation or boost. */
    private fun single(ctx: Context, id: Int, key: String): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_single)
        val look = skin(ctx, v, id, IntArray(0))
        val a = action(key) ?: POOL[0]
        val on = stateOf(ctx, a.key)
        val busy = flashOf(a.key)
        v.setImageViewResource(R.id.w_i0, a.icon)
        v.setInt(R.id.w_i0, "setColorFilter", a.tint)
        v.setTextViewText(R.id.w_l0, busy ?: a.label)
        v.setTextColor(R.id.w_l0, look.fg)
        v.setInt(R.id.w_b0, "setBackgroundResource", if (on == true || busy != null) R.drawable.w_chip_on else R.drawable.w_chip)
        v.setOnClickPendingIntent(R.id.w_b0, actionPi(ctx, a.key))
        return v
    }

    fun slot(ctx: Context, i: Int): String = LockStore.str(ctx, "w_t$i", DEFAULT_SLOTS[i.coerceIn(0, 5)])

    private fun tools(ctx: Context, id: Int, layout: Int, count: Int): RemoteViews {
        val v = RemoteViews(ctx.packageName, layout)
        val look = skin(ctx, v, id, IntArray(0))
        val boxes = intArrayOf(R.id.w_b0, R.id.w_b1, R.id.w_b2, R.id.w_b3, R.id.w_b4, R.id.w_b5)
        val icons = intArrayOf(R.id.w_i0, R.id.w_i1, R.id.w_i2, R.id.w_i3, R.id.w_i4, R.id.w_i5)
        val labels = intArrayOf(R.id.w_l0, R.id.w_l1, R.id.w_l2, R.id.w_l3, R.id.w_l4, R.id.w_l5)
        for (i in 0 until count) {
            val a = action(slot(ctx, i)) ?: POOL[0]
            val on = stateOf(ctx, a.key)
            val label = flashOf(a.key) ?: when (a.key) {
                "touch" -> if (on == true) "Touches on" else "Touches"
                "cpu" -> if (on == true) "CPU on" else "CPU"
                "net" -> when (on) { true -> "5G"; false -> "4G"; else -> "5G / 4G" }
                else -> a.label
            }
            v.setImageViewResource(icons[i], a.icon)
            v.setInt(icons[i], "setColorFilter", a.tint)
            v.setTextViewText(labels[i], label)
            v.setTextColor(labels[i], look.fg)
            v.setInt(boxes[i], "setBackgroundResource", if (on == true || flashOf(a.key) != null) R.drawable.w_chip_on else R.drawable.w_chip)
            v.setOnClickPendingIntent(boxes[i], actionPi(ctx, a.key))
        }
        return v
    }

    // ---- your own words and your own photo

    private fun quote(ctx: Context, id: Int): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_quote)
        skin(ctx, v, id, intArrayOf(R.id.w_q), intArrayOf(R.id.w_qa))
        val q = LockStore.str(ctx, "w${id}_q", "Your words, on your home screen")
        val a = LockStore.str(ctx, "w${id}_qa", "")
        v.setTextViewText(R.id.w_q, q)
        v.setTextViewText(R.id.w_qa, a)
        v.setViewVisibility(R.id.w_qa, if (a.isBlank()) View.GONE else View.VISIBLE)
        size(v, ctx, R.id.w_q, if (q.length > 60) 17f else 21f)
        size(v, ctx, R.id.w_qa, 12f)
        v.setOnClickPendingIntent(R.id.w_bg, appPi(ctx))
        return v
    }

    fun photoFile(ctx: Context, id: Int) = File(ctx.filesDir, "wp_$id.jpg")

    /** Reads the picked picture, keeps a small copy for the widget, and returns whether it worked. */
    fun savePhoto(ctx: Context, id: Int, uri: Uri): Boolean = try {
        val cr = ctx.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1200) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        if (bmp == null) false else {
            val k = 640f / maxOf(bmp.width, bmp.height)
            val small = if (k < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * k).toInt().coerceAtLeast(1), (bmp.height * k).toInt().coerceAtLeast(1), true) else bmp
            photoFile(ctx, id).outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 86, it) }
            true
        }
    } catch (e: Exception) { false }

    private fun photo(ctx: Context, id: Int): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_photo)
        skin(ctx, v, id, IntArray(0))
        val f = photoFile(ctx, id)
        if (f.exists()) {
            try {
                val bmp = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 })
                if (bmp != null) v.setImageViewBitmap(R.id.w_photo, bmp)
            } catch (_: Exception) {}
        }
        v.setOnClickPendingIntent(R.id.w_bg, appPi(ctx))
        return v
    }

    // ---- refreshing

    private fun push(ctx: Context, only: List<String>?) {
        val app = ctx.applicationContext
        val mgr = AppWidgetManager.getInstance(app)
        for ((kind, cls) in kinds) {
            if (only != null && kind !in only) continue
            try {
                for (id in mgr.getAppWidgetIds(ComponentName(app, cls))) mgr.updateAppWidget(id, views(app, kind, id))
            } catch (_: Exception) {}
        }
    }

    fun refreshAll(ctx: Context) = push(ctx, null)

    fun refreshTools(ctx: Context) = push(ctx, listOf("tools", "toolsbar", "screenoff", "torch", "rotate", "boost"))

    /** One widget, for example right after its look was chosen. */
    fun refreshOne(ctx: Context, id: Int) {
        val app = ctx.applicationContext
        try {
            val kind = kindOf(app, id) ?: return
            AppWidgetManager.getInstance(app).updateAppWidget(id, views(app, kind, id))
        } catch (_: Exception) {}
    }

    private var lastStats = 0L

    /** Called by the monitor service with every notification refresh. At most every 30 seconds, only while the screen is on. */
    fun tickStats(ctx: Context) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastStats < 30_000L || !Monitor.screenOn) return
        lastStats = now
        push(ctx, listOf("stats", "battery", "cpu", "ram", "batteryglass"))
    }
}

abstract class AshuWidget(private val kind: String) : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            try { appWidgetManager.updateAppWidget(id, HomeWidgets.views(context, kind, id)) } catch (_: Exception) {}
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        try { HomeWidgets.forget(context, appWidgetIds) } catch (_: Exception) {}
    }
}

class ClockBoldWidget : AshuWidget("bold")
class ClockClassicWidget : AshuWidget("classic")
class ClockWideWidget : AshuWidget("wide")
class ClockDigitalWidget : AshuWidget("digital")
class ClockStackWidget : AshuWidget("stack")
class ClockSerifWidget : AshuWidget("serif")
class WeekdayWidget : AshuWidget("weekday")
class ClockDateWidget : AshuWidget("date")
class DateCompactWidget : AshuWidget("compact")
class ClockWorldWidget : AshuWidget("world")
class StatsWidget : AshuWidget("stats")
class BatteryWidget : AshuWidget("battery")
class CpuWidget : AshuWidget("cpu")
class RamWidget : AshuWidget("ram")
class ToolsWidget : AshuWidget("tools")
class ToolsBarWidget : AshuWidget("toolsbar")
class QuoteWidget : AshuWidget("quote")
class PhotoWidget : AshuWidget("photo")

/** The calendar also redraws itself when the date, the time or the time zone changes, so it is right after midnight. */
class CalendarWidget : AshuWidget("calendar") {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> {
                try { HomeWidgets.calendarStep(context, 0) } catch (_: Exception) {}
            }
        }
    }
}

/** A tap on a tool button of a widget or of the live notification. */
class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val key = i.getStringExtra("a") ?: return
        val app = c.applicationContext
        val p = goAsync()
        // Cleaning RAM can take a few seconds, longer than a receiver may run. The monitor service keeps the process alive.
        if (key == "ram") p.finish()
        Thread {
            try { QuickAct.run(app, key) } catch (_: Exception) {}
            try { HomeWidgets.refreshTools(app) } catch (_: Exception) {}
            if (key != "ram") try { p.finish() } catch (_: Exception) {}
        }.start()
    }
}
