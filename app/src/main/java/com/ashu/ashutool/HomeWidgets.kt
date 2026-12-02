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
import android.os.BatteryManager
import android.os.SystemClock
import android.provider.AlarmClock
import android.text.format.DateFormat
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

/** One quick action: the same list feeds the tools widgets and the buttons of the live notification. */
class QAction(val key: String, val icon: Int, val tint: Int, val label: String)

/**
 * The home screen widgets. They are plain RemoteViews, so nothing extra runs in the background: the clocks are drawn by the
 * launcher, and the stats widgets are refreshed by the monitor service at most every 30 seconds while the screen is on,
 * and only when such a widget is on the home screen. Every widget keeps its own look (see [WidgetConfigActivity]).
 */
object HomeWidgets {
    val POOL = listOf(
        QAction("ram", R.drawable.ic_w_bolt, 0xFFFFC107.toInt(), "Clean RAM"),
        QAction("net", R.drawable.ic_w_signal, 0xFF4ADE80.toInt(), "5G / 4G"),
        QAction("touch", R.drawable.ic_tile_touch, 0xFF38BDF8.toInt(), "Touches"),
        QAction("cpu", R.drawable.ic_tile_cpu, 0xFFFF8A3D.toInt(), "CPU"),
        QAction("vol", R.drawable.ic_w_vol, 0xFFB388FF.toInt(), "Volume"),
        QAction("app", R.drawable.ic_w_gear, 0xFF6EA8FF.toInt(), "Ashutool")
    )

    private val DEFAULT_SLOTS = listOf("ram", "net", "touch", "cpu", "vol", "app")

    fun action(key: String): QAction? = POOL.firstOrNull { it.key == key }

    /** City name to time zone, for the world clock. */
    val ZONES = listOf(
        "UTC" to "UTC",
        "London" to "Europe/London",
        "Paris" to "Europe/Paris",
        "Dubai" to "Asia/Dubai",
        "Delhi" to "Asia/Kolkata",
        "Singapore" to "Asia/Singapore",
        "Tokyo" to "Asia/Tokyo",
        "Sydney" to "Australia/Sydney",
        "New York" to "America/New_York",
        "Los Angeles" to "America/Los_Angeles"
    )

    private val kinds: List<Pair<String, Class<out AppWidgetProvider>>> = listOf(
        "digital" to ClockDigitalWidget::class.java,
        "analog" to ClockAnalogWidget::class.java,
        "stack" to ClockStackWidget::class.java,
        "date" to ClockDateWidget::class.java,
        "world" to ClockWorldWidget::class.java,
        "stats" to StatsWidget::class.java,
        "battery" to BatteryWidget::class.java,
        "cpu" to CpuWidget::class.java,
        "ram" to RamWidget::class.java,
        "tools" to ToolsWidget::class.java,
        "toolsbar" to ToolsBarWidget::class.java
    )

    // ---- the look of one widget: background, colour and text colour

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
        for (id in ids) LockStore.remove(ctx, "w${id}_bg", "w${id}_th", "w${id}_tx")
    }

    private class Look(val fg: Int, val dim: Int, val accent: Int)

    private fun skin(ctx: Context, v: RemoteViews, id: Int, main: IntArray, dim: IntArray = IntArray(0), accent: IntArray = IntArray(0)): Look {
        val st = style(ctx, id)
        v.setViewVisibility(R.id.w_flip, if (st.bg == BG_RAINBOW) View.VISIBLE else View.GONE)
        var bgColor = 0
        var alpha = 255
        var res = R.drawable.w_bg
        var look = Look(0xFFFFFFFF.toInt(), 0xCCFFFFFF.toInt(), 0xFF22D3EE.toInt())
        when (st.bg) {
            BG_SOLID, BG_GLASS -> {
                alpha = if (st.bg == BG_SOLID) 255 else LockStore.int(ctx, "w_alpha", 70).coerceIn(10, 100) * 255 / 100
                when (st.color) {
                    1 -> { bgColor = 0xFFF4F6F8.toInt(); look = Look(0xFF101418.toInt(), 0xFF5B6670.toInt(), 0xFF0E7490.toInt()) }
                    2 -> { bgColor = 0xFF2DE2C0.toInt(); look = Look(0xFF06201A.toInt(), 0xFF2A5A50.toInt(), 0xFF0B3B33.toInt()) }
                    else -> { bgColor = 0xFF11161B.toInt(); look = Look(0xFFFFFFFF.toInt(), 0xFFA8B3BD.toInt(), 0xFF22D3EE.toInt()) }
                }
            }
            BG_CLEAR -> {
                alpha = 0
                if (st.text == 1) look = Look(0xFF101418.toInt(), 0xFF3C4650.toInt(), 0xFF0E7490.toInt())
            }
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

    private fun appPi(ctx: Context): PendingIntent =
        PendingIntent.getActivity(ctx, 9002, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags())

    /** The tap of a tool: a broadcast to our own receiver. "app" just opens Ashutool. */
    fun actionPi(ctx: Context, key: String): PendingIntent {
        if (key == "app") return appPi(ctx)
        val i = Intent(ctx, WidgetActionReceiver::class.java).setAction("com.ashu.ashutool.QUICK.$key").putExtra("a", key)
        return PendingIntent.getBroadcast(ctx, ("act_$key").hashCode(), i, flags())
    }

    // ---- the widgets

    fun views(ctx: Context, kind: String, id: Int): RemoteViews = when (kind) {
        "digital" -> digital(ctx, id)
        "analog" -> analog(ctx, id)
        "stack" -> stack(ctx, id)
        "date" -> dateCard(ctx, id)
        "world" -> world(ctx, id)
        "stats" -> stats(ctx, id)
        "battery", "cpu", "ram" -> meter(ctx, id, kind)
        "tools" -> tools(ctx, id, R.layout.w_tools, 6)
        else -> tools(ctx, id, R.layout.w_tools_bar, 4)
    }

    private fun digital(ctx: Context, id: Int): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_clock_digital)
        skin(ctx, v, id, intArrayOf(R.id.w_time), intArrayOf(R.id.w_date))
        val sec = LockStore.bool(ctx, "w_sec", false)
        setFmt(v, R.id.w_time, timeFmt(ctx, sec))
        size(v, ctx, R.id.w_time, if (sec) 44f else 54f)
        size(v, ctx, R.id.w_date, 15f)
        v.setOnClickPendingIntent(R.id.w_bg, clockPi(ctx))
        return v
    }

    private fun analog(ctx: Context, id: Int): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_clock_analog)
        val look = skin(ctx, v, id, intArrayOf(R.id.w_date))
        val light = look.fg == 0xFFFFFFFF.toInt()
        v.setViewVisibility(R.id.w_an_w, if (light) View.VISIBLE else View.GONE)
        v.setViewVisibility(R.id.w_an_d, if (light) View.GONE else View.VISIBLE)
        size(v, ctx, R.id.w_date, 13f)
        v.setOnClickPendingIntent(R.id.w_bg, clockPi(ctx))
        return v
    }

    private fun stack(ctx: Context, id: Int): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_clock_stack)
        skin(ctx, v, id, intArrayOf(R.id.w_hh, R.id.w_date), accent = intArrayOf(R.id.w_mm))
        setFmt(v, R.id.w_hh, if (h24(ctx)) "HH" else "hh")
        setFmt(v, R.id.w_mm, "mm")
        size(v, ctx, R.id.w_hh, 66f)
        size(v, ctx, R.id.w_mm, 66f)
        size(v, ctx, R.id.w_date, 13f)
        v.setOnClickPendingIntent(R.id.w_bg, clockPi(ctx))
        return v
    }

    private fun dateCard(ctx: Context, id: Int): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_clock_date)
        skin(ctx, v, id, intArrayOf(R.id.w_dow), intArrayOf(R.id.w_time), intArrayOf(R.id.w_month))
        setFmt(v, R.id.w_time, timeFmt(ctx, false))
        size(v, ctx, R.id.w_dow, 32f)
        size(v, ctx, R.id.w_month, 18f)
        size(v, ctx, R.id.w_time, 20f)
        v.setOnClickPendingIntent(R.id.w_bg, clockPi(ctx))
        return v
    }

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
            size(v, ctx, times[i], 24f)
            size(v, ctx, names[i], 15f)
        }
        v.setOnClickPendingIntent(R.id.w_bg, clockPi(ctx))
        return v
    }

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
        val ct = if (s.cpuTemp > 0f) " · ${s.cpuTemp.toInt()}°C" else ""
        v.setTextViewText(R.id.w_l1, "CPU ${s.cpu.toInt()}%$ct")
        v.setProgressBar(R.id.w_p1, 100, s.cpu.toInt().coerceIn(0, 100), false)
        v.setTextViewText(R.id.w_l2, if (s.ramTotalMb > 0L) "RAM ${s.ramPct.toInt()}% · ${gb(s.ramUsedMb)} / ${gb(s.ramTotalMb)}" else "RAM")
        v.setProgressBar(R.id.w_p2, 100, s.ramPct.toInt().coerceIn(0, 100), false)
        val bt = if (b.tempC > 0f) " · ${b.tempC.toInt()}°C" else ""
        v.setTextViewText(R.id.w_l3, "Battery $level%$bt" + if (b.charging) " · charging" else "")
        v.setProgressBar(R.id.w_p3, 100, level.coerceIn(0, 100), false)
        for (r in rows) size(v, ctx, r, 14f)
        v.setOnClickPendingIntent(R.id.w_bg, appPi(ctx))
        return v
    }

    /** Battery, CPU and RAM share one layout. */
    private fun meter(ctx: Context, id: Int, kind: String): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_meter)
        skin(ctx, v, id, intArrayOf(R.id.w_big), intArrayOf(R.id.w_sub, R.id.w_sub2))
        val s = Monitor.snap.value
        val b = s.batt
        val icon: Int
        val tint: Int
        val big: String
        val sub: String
        val sub2: String
        val bar: Int
        val pct: Int
        when (kind) {
            "cpu" -> {
                val online = s.cores.filter { it.online }
                val top = online.maxOfOrNull { it.khz } ?: 0
                icon = R.drawable.ic_tile_cpu; tint = 0xFF22D3EE.toInt()
                pct = s.cpu.toInt().coerceIn(0, 100)
                big = "$pct%"
                sub = if (s.cpuTemp > 0f) "${s.cpuTemp.toInt()}°C" else "CPU"
                sub2 = if (online.isNotEmpty()) "${online.size} cores" + (if (top > 0) String.format(Locale.US, " · %.1f GHz", top / 1_000_000f) else "") else ""
                bar = R.id.w_pc
            }
            "ram" -> {
                icon = R.drawable.ic_tile_ram; tint = 0xFFA78BFA.toInt()
                pct = s.ramPct.toInt().coerceIn(0, 100)
                big = "$pct%"
                sub = if (s.ramTotalMb > 0L) "${gb(s.ramUsedMb)} / ${gb(s.ramTotalMb)}" else "RAM"
                sub2 = if (s.ramTotalMb > 0L) gb((s.ramTotalMb - s.ramUsedMb).coerceAtLeast(0L)) + " free" else ""
                bar = R.id.w_pr
            }
            else -> {
                val level = if (b.level > 0) b.level else levelNow(ctx)
                icon = R.drawable.ic_w_batt; tint = 0xFF4ADE80.toInt()
                pct = level.coerceIn(0, 100)
                big = "$level%"
                sub = if (b.charging) "Charging" else "On battery"
                val cur = if (b.ma != 0) "${abs(b.ma)} mA" else ""
                val temp = if (b.tempC > 0f) "${b.tempC.toInt()}°C" else ""
                sub2 = listOf(temp, cur).filter { it.isNotEmpty() }.joinToString(" · ")
                bar = R.id.w_pb
            }
        }
        v.setImageViewResource(R.id.w_ic, icon)
        v.setInt(R.id.w_ic, "setColorFilter", tint)
        v.setTextViewText(R.id.w_big, big)
        v.setTextViewText(R.id.w_sub, sub)
        v.setTextViewText(R.id.w_sub2, sub2)
        v.setViewVisibility(R.id.w_pc, if (bar == R.id.w_pc) View.VISIBLE else View.GONE)
        v.setViewVisibility(R.id.w_pr, if (bar == R.id.w_pr) View.VISIBLE else View.GONE)
        v.setViewVisibility(R.id.w_pb, if (bar == R.id.w_pb) View.VISIBLE else View.GONE)
        v.setProgressBar(bar, 100, pct, false)
        size(v, ctx, R.id.w_big, 40f)
        size(v, ctx, R.id.w_sub, 14f)
        size(v, ctx, R.id.w_sub2, 12f)
        v.setOnClickPendingIntent(R.id.w_bg, appPi(ctx))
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
            v.setImageViewResource(icons[i], a.icon)
            v.setInt(icons[i], "setColorFilter", a.tint)
            v.setTextViewText(labels[i], a.label)
            v.setTextColor(labels[i], look.fg)
            v.setOnClickPendingIntent(boxes[i], actionPi(ctx, a.key))
        }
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

    /** After a look setting changed. */
    fun refreshAll(ctx: Context) = push(ctx, null)

    fun refreshTools(ctx: Context) = push(ctx, listOf("tools", "toolsbar"))

    /** One widget, for example right after its look was chosen. */
    fun refreshOne(ctx: Context, id: Int) {
        val app = ctx.applicationContext
        try {
            val mgr = AppWidgetManager.getInstance(app)
            val name = mgr.getAppWidgetInfo(id)?.provider?.className ?: return
            val kind = kinds.firstOrNull { it.second.name == name }?.first ?: return
            mgr.updateAppWidget(id, views(app, kind, id))
        } catch (_: Exception) {}
    }

    private var lastStats = 0L

    /** Called by the monitor service with every notification refresh. At most every 30 seconds, only while the screen is on. */
    fun tickStats(ctx: Context) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastStats < 30_000L || !Monitor.screenOn) return
        lastStats = now
        push(ctx, listOf("stats", "battery", "cpu", "ram"))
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

class ClockDigitalWidget : AshuWidget("digital")
class ClockAnalogWidget : AshuWidget("analog")
class ClockStackWidget : AshuWidget("stack")
class ClockDateWidget : AshuWidget("date")
class ClockWorldWidget : AshuWidget("world")
class StatsWidget : AshuWidget("stats")
class BatteryWidget : AshuWidget("battery")
class CpuWidget : AshuWidget("cpu")
class RamWidget : AshuWidget("ram")
class ToolsWidget : AshuWidget("tools")
class ToolsBarWidget : AshuWidget("toolsbar")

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
