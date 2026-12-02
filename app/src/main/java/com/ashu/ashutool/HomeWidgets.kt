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
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.AlarmClock
import android.text.format.DateFormat
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

/** One quick action. The same list feeds the tools widgets and the buttons of the live notification. */
class QAction(val key: String, val emoji: String, val label: String)

/**
 * The home screen widgets. They are plain RemoteViews, so nothing extra runs in the background:
 * the clocks are drawn by the launcher itself, and the two stats widgets are refreshed by the monitor
 * service at most every 30 seconds while the screen is on, and only when such a widget is on the home screen.
 */
object HomeWidgets {
    val POOL = listOf(
        QAction("ram", "⚡", "Clean RAM"),
        QAction("torch", "🔦", "Torch"),
        QAction("sound", "🔔", "Sound"),
        QAction("net", "📶", "5G / 4G"),
        QAction("dark", "🌙", "Dark mode"),
        QAction("awake", "☕", "Stay awake"),
        QAction("hz", "📺", "Refresh rate"),
        QAction("touch", "👆", "Touches"),
        QAction("anim", "🎬", "Animations"),
        QAction("app", "⚙", "Ashutool")
    )

    private val DEFAULT_SLOTS = listOf("ram", "torch", "sound", "net", "dark", "app")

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
        "tools" to ToolsWidget::class.java,
        "toolsbar" to ToolsBarWidget::class.java
    )

    // ---- look

    private class Th(val bg: Int, val fg: Int, val dim: Int, val dark: Boolean, val clear: Boolean = false)

    private fun theme(ctx: Context): Th = when (LockStore.int(ctx, "w_theme", 0)) {
        1 -> Th(0xFFF4F6F8.toInt(), 0xFF101418.toInt(), 0xFF5B6670.toInt(), false)
        2 -> Th(0xFF2DE2C0.toInt(), 0xFF06201A.toInt(), 0xFF2A5A50.toInt(), false)
        3 -> Th(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFFE0E6EA.toInt(), true, true)
        else -> Th(0xFF11161B.toInt(), 0xFFFFFFFF.toInt(), 0xFFA8B3BD.toInt(), true)
    }

    private fun skin(ctx: Context, v: RemoteViews, main: IntArray, dim: IntArray = IntArray(0)): Th {
        val th = theme(ctx)
        val a = if (th.clear) 0 else LockStore.int(ctx, "w_alpha", 78).coerceIn(0, 100) * 255 / 100
        v.setInt(R.id.w_bg, "setColorFilter", th.bg)
        v.setInt(R.id.w_bg, "setImageAlpha", a)
        for (id in main) v.setTextColor(id, th.fg)
        for (id in dim) v.setTextColor(id, th.dim)
        return th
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

    private fun timeFmt(ctx: Context, seconds: Boolean): String {
        val base = if (h24(ctx)) "HH:mm" else "h:mm"
        return if (seconds) "$base:ss" else base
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

    fun views(ctx: Context, kind: String): RemoteViews = when (kind) {
        "digital" -> digital(ctx)
        "analog" -> analog(ctx)
        "stack" -> stack(ctx)
        "date" -> dateCard(ctx)
        "world" -> world(ctx)
        "stats" -> stats(ctx)
        "battery" -> battery(ctx)
        "tools" -> tools(ctx, R.layout.w_tools, 6)
        else -> tools(ctx, R.layout.w_tools_bar, 4)
    }

    private fun digital(ctx: Context): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_clock_digital)
        skin(ctx, v, intArrayOf(R.id.w_time), intArrayOf(R.id.w_date))
        val sec = LockStore.bool(ctx, "w_sec", false)
        setFmt(v, R.id.w_time, timeFmt(ctx, sec))
        size(v, ctx, R.id.w_time, if (sec) 44f else 54f)
        size(v, ctx, R.id.w_date, 15f)
        v.setOnClickPendingIntent(R.id.w_bg, clockPi(ctx))
        return v
    }

    private fun analog(ctx: Context): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_clock_analog)
        val th = skin(ctx, v, intArrayOf(R.id.w_date))
        v.setViewVisibility(R.id.w_an_w, if (th.dark) View.VISIBLE else View.GONE)
        v.setViewVisibility(R.id.w_an_d, if (th.dark) View.GONE else View.VISIBLE)
        size(v, ctx, R.id.w_date, 13f)
        v.setOnClickPendingIntent(R.id.w_bg, clockPi(ctx))
        return v
    }

    private fun stack(ctx: Context): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_clock_stack)
        skin(ctx, v, intArrayOf(R.id.w_hh), intArrayOf(R.id.w_mm, R.id.w_date))
        setFmt(v, R.id.w_hh, if (h24(ctx)) "HH" else "hh")
        setFmt(v, R.id.w_mm, "mm")
        size(v, ctx, R.id.w_hh, 66f)
        size(v, ctx, R.id.w_mm, 66f)
        size(v, ctx, R.id.w_date, 13f)
        v.setOnClickPendingIntent(R.id.w_bg, clockPi(ctx))
        return v
    }

    private fun dateCard(ctx: Context): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_clock_date)
        skin(ctx, v, intArrayOf(R.id.w_day, R.id.w_dow), intArrayOf(R.id.w_month, R.id.w_time))
        setFmt(v, R.id.w_time, timeFmt(ctx, false))
        size(v, ctx, R.id.w_day, 64f)
        size(v, ctx, R.id.w_dow, 20f)
        size(v, ctx, R.id.w_month, 13f)
        size(v, ctx, R.id.w_time, 24f)
        v.setOnClickPendingIntent(R.id.w_bg, clockPi(ctx))
        return v
    }

    fun zoneId(ctx: Context, slot: Int): String =
        LockStore.str(ctx, "w_z$slot", if (slot == 1) "Europe/London" else "America/New_York")

    private fun zoneName(id: String): String = ZONES.firstOrNull { it.second == id }?.first ?: id.substringAfter('/').replace('_', ' ')

    private fun world(ctx: Context): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_clock_world)
        val names = intArrayOf(R.id.w_n0, R.id.w_n1, R.id.w_n2)
        val times = intArrayOf(R.id.w_t0, R.id.w_t1, R.id.w_t2)
        skin(ctx, v, times, names)
        val f = timeFmt(ctx, false)
        val local = TimeZone.getDefault().id.substringAfter('/').replace('_', ' ')
        v.setTextViewText(R.id.w_n0, local)
        for (i in 1..2) {
            val id = zoneId(ctx, i)
            v.setTextViewText(names[i], zoneName(id))
            v.setString(times[i], "setTimeZone", id)
        }
        for (i in 0..2) {
            setFmt(v, times[i], f)
            size(v, ctx, times[i], 26f)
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

    private fun stats(ctx: Context): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_stats)
        skin(ctx, v, intArrayOf(R.id.w_l1, R.id.w_l2, R.id.w_l3))
        val s = Monitor.snap.value
        val b = s.batt
        val level = if (b.level > 0) b.level else levelNow(ctx)
        val ct = if (s.cpuTemp > 0f) " · ${s.cpuTemp.toInt()}°C" else ""
        v.setTextViewText(R.id.w_l1, "CPU ${s.cpu.toInt()}%$ct")
        v.setProgressBar(R.id.w_p1, 100, s.cpu.toInt().coerceIn(0, 100), false)
        val ram = if (s.ramTotalMb > 0L) "RAM ${s.ramPct.toInt()}% · ${gb(s.ramUsedMb)} / ${gb(s.ramTotalMb)}" else "RAM"
        v.setTextViewText(R.id.w_l2, ram)
        v.setProgressBar(R.id.w_p2, 100, s.ramPct.toInt().coerceIn(0, 100), false)
        val bt = if (b.tempC > 0f) " · ${b.tempC.toInt()}°C" else ""
        v.setTextViewText(R.id.w_l3, "Battery $level%$bt" + if (b.charging) " ⚡" else "")
        v.setProgressBar(R.id.w_p3, 100, level.coerceIn(0, 100), false)
        for (i in intArrayOf(R.id.w_l1, R.id.w_l2, R.id.w_l3)) size(v, ctx, i, 14f)
        v.setOnClickPendingIntent(R.id.w_bg, appPi(ctx))
        return v
    }

    private fun battery(ctx: Context): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.w_battery)
        skin(ctx, v, intArrayOf(R.id.w_big), intArrayOf(R.id.w_sub, R.id.w_sub2))
        val b = Monitor.snap.value.batt
        val level = if (b.level > 0) b.level else levelNow(ctx)
        v.setTextViewText(R.id.w_big, "$level%")
        val bt = if (b.tempC > 0f) " · ${b.tempC.toInt()}°C" else ""
        v.setTextViewText(R.id.w_sub, (if (b.charging) "Charging" else "On battery") + bt)
        v.setProgressBar(R.id.w_p1, 100, level.coerceIn(0, 100), false)
        val cur = if (b.ma != 0) "${abs(b.ma)} mA" else ""
        val volt = if (b.mv > 0) String.format(Locale.US, "%.2f V", b.mv / 1000f) else ""
        v.setTextViewText(R.id.w_sub2, listOf(cur, volt).filter { it.isNotEmpty() }.joinToString(" · "))
        size(v, ctx, R.id.w_big, 42f)
        size(v, ctx, R.id.w_sub, 14f)
        size(v, ctx, R.id.w_sub2, 12f)
        v.setOnClickPendingIntent(R.id.w_bg, appPi(ctx))
        return v
    }

    fun slot(ctx: Context, i: Int): String = LockStore.str(ctx, "w_t$i", DEFAULT_SLOTS[i.coerceIn(0, 5)])

    private fun tools(ctx: Context, layout: Int, count: Int): RemoteViews {
        val v = RemoteViews(ctx.packageName, layout)
        val th = skin(ctx, v, IntArray(0))
        val ids = intArrayOf(R.id.w_b0, R.id.w_b1, R.id.w_b2, R.id.w_b3, R.id.w_b4, R.id.w_b5)
        for (i in 0 until count) {
            val a = action(slot(ctx, i)) ?: POOL[0]
            val label = if (a.key == "sound") Ringer.label(Ringer.mode(ctx)) else a.label
            v.setTextViewText(ids[i], "${a.emoji}\n$label")
            v.setTextColor(ids[i], th.fg)
            v.setOnClickPendingIntent(ids[i], actionPi(ctx, a.key))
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
                val ids = mgr.getAppWidgetIds(ComponentName(app, cls))
                if (ids.isNotEmpty()) mgr.updateAppWidget(ids, views(app, kind))
            } catch (_: Exception) {}
        }
    }

    /** After a look setting changed. */
    fun refreshAll(ctx: Context) = push(ctx, null)

    /** After a tool was used, so a label like "Ring" or "Vibrate" shows the new state. */
    fun refreshTools(ctx: Context) = push(ctx, listOf("tools", "toolsbar"))

    private var lastStats = 0L

    /** Called by the monitor service with every notification refresh. At most once every 30 seconds, and only while the screen is on. */
    fun tickStats(ctx: Context) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastStats < 30_000L || !Monitor.screenOn) return
        lastStats = now
        push(ctx, listOf("stats", "battery"))
    }
}

abstract class AshuWidget(private val kind: String) : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        try { appWidgetManager.updateAppWidget(appWidgetIds, HomeWidgets.views(context, kind)) } catch (_: Exception) {}
    }
}

class ClockDigitalWidget : AshuWidget("digital")
class ClockAnalogWidget : AshuWidget("analog")
class ClockStackWidget : AshuWidget("stack")
class ClockDateWidget : AshuWidget("date")
class ClockWorldWidget : AshuWidget("world")
class StatsWidget : AshuWidget("stats")
class BatteryWidget : AshuWidget("battery")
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
