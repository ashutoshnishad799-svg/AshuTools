/*
 * Ashutool - root toolkit for custom ROMs
 * Copyright (C) 2026 Ashutosh Nishad
 * Telegram: @ashutosh_07x (https://t.me/ashutosh_07x)
 *
 * Free software under the GNU GPL v3.0 or later, with the attribution terms in NOTICE.
 * Keep this header and the author credit in every copy and modified version.
 */

package com.ashu.ashutool

import android.app.AlertDialog
import android.content.Context
import android.content.res.Configuration
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.display.DisplayManager
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.view.ContextThemeWrapper
import android.view.Display
import java.util.Locale

/**
 * More quick settings tiles, for the control center, and the switches behind them.
 * The same switches are used by the tools widgets and by the buttons of the live notification, so there is one
 * piece of code for each. Everything that needs root runs off the main thread.
 */
object Toggles {
    private val main = Handler(Looper.getMainLooper())

    fun say(ctx: Context, msg: String) {
        val app = ctx.applicationContext
        main.post { toast(app, msg) }
    }

    // ---- dark mode
    fun night(ctx: Context): Boolean =
        (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    fun setNight(on: Boolean): Boolean = Root.ok("cmd uimode night ${if (on) "yes" else "no"}")

    // ---- show touches
    fun touches(ctx: Context): Boolean = try {
        Settings.System.getInt(ctx.contentResolver, "show_touches", 0) == 1
    } catch (e: Exception) { false }

    fun setTouches(on: Boolean): Boolean = Root.ok("settings put system show_touches ${if (on) 1 else 0}")

    // ---- animation speed: 1x, 0.5x, off
    fun anim(ctx: Context): Float = try {
        Settings.Global.getFloat(ctx.contentResolver, "animator_duration_scale", 1f)
    } catch (e: Exception) { 1f }

    fun nextAnim(cur: Float): Float = when {
        cur >= 0.99f -> 0.5f
        cur > 0.01f -> 0f
        else -> 1f
    }

    fun animLabel(s: Float): String = when {
        s <= 0.01f -> "Off"
        s < 0.99f -> "0.5x"
        else -> "1x"
    }

    fun setAnim(s: Float): Boolean {
        val v = if (s <= 0.01f) "0" else if (s < 0.99f) "0.5" else "1.0"
        return Root.ok(
            "settings put global window_animation_scale $v",
            "settings put global transition_animation_scale $v",
            "settings put global animator_duration_scale $v"
        )
    }

    // ---- stay awake: a long screen timeout, and the old one back
    private const val LONG_MS = 1_800_000

    fun timeout(ctx: Context): Int = try {
        Settings.System.getInt(ctx.contentResolver, "screen_off_timeout", 60_000)
    } catch (e: Exception) { 60_000 }

    fun awake(ctx: Context): Boolean = timeout(ctx) >= LONG_MS

    fun toggleAwake(ctx: Context): Boolean {
        val cur = timeout(ctx)
        return if (cur >= LONG_MS) {
            val back = LockStore.int(ctx, "awake_orig", 60_000).coerceIn(15_000, 600_000)
            Root.ok("settings put system screen_off_timeout $back")
        } else {
            LockStore.setInt(ctx, "awake_orig", cur)
            Root.ok("settings put system screen_off_timeout $LONG_MS")
        }
    }

    // ---- refresh rate: automatic, then each rate the screen can do
    fun rates(ctx: Context): List<Int> = try {
        val d = ctx.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        d.supportedModes.map { Math.round(it.refreshRate) }.distinct().sorted()
    } catch (e: Exception) { emptyList() }

    /** 0 is automatic, anything else is the rate that is locked. */
    fun lockedRate(ctx: Context): Int = try {
        val mn = Settings.System.getFloat(ctx.contentResolver, "min_refresh_rate", 0f)
        val pk = Settings.System.getFloat(ctx.contentResolver, "peak_refresh_rate", 0f)
        if (mn > 0f && Math.abs(mn - pk) < 1f) Math.round(mn) else 0
    } catch (e: Exception) { 0 }

    fun nextRate(ctx: Context): Int {
        val seq = listOf(0) + rates(ctx)
        val i = seq.indexOf(lockedRate(ctx))
        return seq[(if (i < 0) 0 else i + 1) % seq.size]
    }

    fun setRate(r: Int): Boolean =
        if (r <= 0) Root.ok("settings delete system min_refresh_rate", "settings delete system peak_refresh_rate")
        else Root.ok("settings put system min_refresh_rate ${r}.0", "settings put system peak_refresh_rate ${r}.0")
}

/** The torch. No camera permission is needed for it. */
object Torch {
    private fun flashId(cm: CameraManager): String? = try {
        cm.cameraIdList.firstOrNull {
            try { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true } catch (e: Exception) { false }
        }
    } catch (e: Exception) { null }

    fun set(ctx: Context, on: Boolean) {
        try {
            val cm = ctx.getSystemService(CameraManager::class.java)
            val id = flashId(cm) ?: run { Toggles.say(ctx, "This phone has no torch"); return }
            cm.setTorchMode(id, on)
        } catch (e: Exception) {
            Toggles.say(ctx, "The torch is busy or not available")
        }
    }

    /** Reads the state once from the system, then flips it. Used where nothing watches the torch. */
    fun toggle(ctx: Context) {
        try {
            val cm = ctx.getSystemService(CameraManager::class.java)
            val id = flashId(cm) ?: run { Toggles.say(ctx, "This phone has no torch"); return }
            val h = Handler(Looper.getMainLooper())
            val cb = object : CameraManager.TorchCallback() {
                var done = false
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    if (cameraId != id || done) return
                    done = true
                    try { cm.setTorchMode(id, !enabled) } catch (_: Exception) {}
                    h.post { try { cm.unregisterTorchCallback(this) } catch (_: Exception) {} }
                }
            }
            cm.registerTorchCallback(cb, h)
        } catch (e: Exception) {
            Toggles.say(ctx, "The torch is busy or not available")
        }
    }
}

/** What a tool button of a widget or of the notification does. Call off the main thread. */
object QuickAct {
    private fun needRoot(ctx: Context): Boolean {
        if (Root.isGranted()) return true
        Toggles.say(ctx, "Root is needed for this")
        return false
    }

    fun run(ctx: Context, key: String) {
        when (key) {
            "torch" -> Torch.toggle(ctx)
            "sound" -> Ringer.cycle(ctx)
            "net" -> {
                val want = NetMode.known(ctx) != true
                IslandHub.flashNet(ctx, want)
                NetMode.apply(ctx, want) { err -> if (err.isNotEmpty()) Toggles.say(ctx, "5G / 4G did not change: ${err.take(70)}") }
            }
            "ram" -> if (needRoot(ctx)) {
                val n = Sys.boost(ctx)
                Monitor.kick(ctx)
                Toggles.say(ctx, if (n > 0) "RAM cleaned, $n apps stopped" else "RAM cleaned")
            }
            "dark" -> if (needRoot(ctx)) Toggles.setNight(!Toggles.night(ctx))
            "awake" -> if (needRoot(ctx)) {
                Toggles.toggleAwake(ctx)
                Toggles.say(ctx, if (Toggles.awake(ctx)) "Screen stays on for 30 minutes" else "Screen timeout is back")
            }
            "hz" -> if (needRoot(ctx)) {
                val r = Toggles.nextRate(ctx)
                Toggles.setRate(r)
                Toggles.say(ctx, if (r == 0) "Refresh rate: auto" else "Refresh rate: $r Hz")
            }
            "touch" -> if (needRoot(ctx)) Toggles.setTouches(!Toggles.touches(ctx))
            "anim" -> if (needRoot(ctx)) {
                val s = Toggles.nextAnim(Toggles.anim(ctx))
                Toggles.setAnim(s)
                Toggles.say(ctx, "Animations: ${Toggles.animLabel(s)}")
            }
        }
    }
}

/** Shared parts of the new tiles. */
abstract class BaseTile : TileService() {
    protected val main = Handler(Looper.getMainLooper())
    @Volatile protected var busy = false

    abstract fun refresh()

    override fun onStartListening() { refresh() }
    override fun onTileAdded() { refresh() }

    protected fun paint(label: String, sub: String, on: Boolean, res: Int) {
        val t = qsTile ?: return
        t.label = label
        t.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.icon = Icon.createWithResource(this, res)
        if (Build.VERSION.SDK_INT >= 29) t.subtitle = sub
        t.updateTile()
    }

    /** Runs a root job off the main thread and paints again when it is done. */
    protected fun job(wait: Long = 400L, work: () -> Unit) {
        if (busy) return
        busy = true
        main.post { refresh() }
        val app = applicationContext
        Thread {
            try {
                if (Root.isGranted()) work() else Toggles.say(app, "Root is needed for this tile")
            } catch (_: Exception) {}
            busy = false
            main.postDelayed({ refresh() }, wait)
        }.start()
    }
}

/** CPU temperature and load on the tile. A tap opens a small window with every core. */
class CpuTile : BaseTile() {
    private var loop: Runnable? = null

    private fun ghz(khz: Int): String = String.format(Locale.US, "%.2f GHz", khz / 1_000_000f)

    override fun refresh() {
        val s = Monitor.snap.value
        val online = s.cores.filter { it.online }
        val top = online.maxOfOrNull { it.khz } ?: 0
        val label = if (s.cpuTemp > 0f) "CPU ${s.cpuTemp.toInt()}°C" else "CPU"
        val sub = "${s.cpu.toInt()}% · ${online.size} cores" + if (top > 0) " · ${ghz(top)}" else ""
        paint(label, sub, s.cpuTemp >= 50f, R.drawable.ic_tile_cpu)
    }

    override fun onStartListening() {
        super.onStartListening()
        Monitor.start(applicationContext)
        val r = object : Runnable {
            override fun run() {
                Monitor.kick(applicationContext)
                main.postDelayed({ refresh() }, 1200)
                main.postDelayed(this, 3000)
            }
        }
        loop = r
        main.post(r)
    }

    override fun onStopListening() {
        loop?.let { main.removeCallbacks(it) }
        loop = null
    }

    override fun onClick() {
        val s = Monitor.snap.value
        val lines = ArrayList<String>()
        lines.add("Temperature: " + if (s.cpuTemp > 0f) "${s.cpuTemp.toInt()}°C" else "not available")
        lines.add("Load: ${s.cpu.toInt()}%    Governor: ${s.gov}")
        lines.add("")
        for (c in s.cores) {
            lines.add("Core ${c.id}: " + if (c.online) "${c.khz / 1000} MHz  (max ${c.maxKhz / 1000})" else "offline")
        }
        val d = AlertDialog.Builder(ContextThemeWrapper(this, android.R.style.Theme_DeviceDefault_Dialog_Alert))
            .setTitle("CPU")
            .setMessage(lines.joinToString("\n"))
            .setPositiveButton("Close", null)
            .create()
        showDialog(d)
    }
}

/** Closes background apps and drops caches. Shows the free memory. */
class RamTile : BaseTile() {
    override fun refresh() {
        val s = Monitor.snap.value
        val free = (s.ramTotalMb - s.ramUsedMb).coerceAtLeast(0L) / 1024f
        val sub = if (busy) "Cleaning..." else String.format(Locale.US, "%.1f GB free", free)
        paint("Clean RAM", sub, busy, R.drawable.ic_tile_ram)
    }

    override fun onClick() {
        val app = applicationContext
        job(1200L) {
            val n = Sys.boost(app)
            Monitor.kick(app)
            Toggles.say(app, if (n > 0) "RAM cleaned, $n apps stopped" else "RAM cleaned")
        }
    }
}

/** The torch. It follows the real state, so it is right when you switch it elsewhere too. */
class TorchTile : BaseTile() {
    private var on = false
    private var cb: CameraManager.TorchCallback? = null

    override fun refresh() { paint("Torch", if (on) "On" else "Off", on, R.drawable.ic_tile_torch) }

    override fun onStartListening() {
        super.onStartListening()
        try {
            val cm = getSystemService(CameraManager::class.java)
            val c = object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    on = enabled
                    main.post { refresh() }
                }
            }
            cm.registerTorchCallback(c, main)
            cb = c
        } catch (_: Exception) {}
    }

    override fun onStopListening() {
        val c = cb ?: return
        try { getSystemService(CameraManager::class.java).unregisterTorchCallback(c) } catch (_: Exception) {}
        cb = null
    }

    override fun onClick() { Torch.set(applicationContext, !on) }
}

/** Keeps the screen on for 30 minutes, then the old timeout comes back with the next tap. */
class AwakeTile : BaseTile() {
    override fun refresh() {
        val on = Toggles.awake(this)
        val sub = if (on) "30 min timeout" else "Timeout ${Toggles.timeout(this) / 1000} s"
        paint("Stay awake", sub, on, R.drawable.ic_tile_awake)
    }

    override fun onClick() {
        val app = applicationContext
        job { Toggles.toggleAwake(app) }
    }
}

class DarkTile : BaseTile() {
    override fun refresh() {
        val on = Toggles.night(this)
        paint("Dark mode", if (on) "On" else "Off", on, R.drawable.ic_tile_dark)
    }

    override fun onClick() {
        val app = applicationContext
        job(900L) { Toggles.setNight(!Toggles.night(app)) }
    }
}

/** Auto, then every rate the screen supports. */
class HzTile : BaseTile() {
    override fun refresh() {
        val r = Toggles.lockedRate(this)
        paint("Refresh rate", if (r == 0) "Auto" else "$r Hz", r > 0, R.drawable.ic_tile_hz)
    }

    override fun onClick() {
        val app = applicationContext
        job { Toggles.setRate(Toggles.nextRate(app)) }
    }
}

class TouchTile : BaseTile() {
    override fun refresh() {
        val on = Toggles.touches(this)
        paint("Show touches", if (on) "On" else "Off", on, R.drawable.ic_tile_touch)
    }

    override fun onClick() {
        val app = applicationContext
        job { Toggles.setTouches(!Toggles.touches(app)) }
    }
}

/** Animation speed: 1x, 0.5x, off. */
class AnimTile : BaseTile() {
    override fun refresh() {
        val s = Toggles.anim(this)
        paint("Animations", Toggles.animLabel(s), s < 0.99f, R.drawable.ic_tile_anim)
    }

    override fun onClick() {
        val app = applicationContext
        job { Toggles.setAnim(Toggles.nextAnim(Toggles.anim(app))) }
    }
}
