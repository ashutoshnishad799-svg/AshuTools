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
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import java.util.Locale

/**
 * The few extra tools that a ROM does not already have, as quick settings tiles, widget buttons and notification buttons.
 * Things every ROM has (torch, dark mode, refresh rate, animations, screen recording) are not here on purpose.
 */
object Toggles {
    private val main = Handler(Looper.getMainLooper())

    fun say(ctx: Context, msg: String) {
        val app = ctx.applicationContext
        main.post { toast(app, msg) }
    }

    fun touches(ctx: Context): Boolean = try {
        Settings.System.getInt(ctx.contentResolver, "show_touches", 0) == 1
    } catch (e: Exception) { false }

    /** Instant for the screen: the caller paints first, this only talks to the system. */
    fun setTouches(on: Boolean): Boolean = Root.ok("settings put system show_touches ${if (on) 1 else 0}")
}

/** The CPU readout at the top of the screen: see-through text, never takes a touch. */
object CpuOv {
    fun on(ctx: Context): Boolean = LockStore.bool(ctx, "cpu_ov", false)

    fun set(ctx: Context, on: Boolean) {
        val app = ctx.applicationContext
        LockStore.setBool(app, "cpu_ov", on)
        val svc = MonitorService.instance
        if (svc != null) svc.wakeSpeed()
        else if (on) try { ContextCompat.startForegroundService(app, Intent(app, MonitorService::class.java)) } catch (_: Exception) {}
    }
}

/** What a tool button of a widget or of the notification does. Call off the main thread. */
object QuickAct {
    fun run(ctx: Context, key: String) {
        when (key) {
            "net" -> {
                val want = NetMode.known(ctx) != true
                IslandHub.flashNet(ctx, want)
                NetMode.apply(ctx, want) { err -> if (err.isNotEmpty()) Toggles.say(ctx, "5G / 4G did not change: ${err.take(70)}") }
            }
            "ram" -> {
                if (!Root.isGranted()) { Toggles.say(ctx, "Root is needed for this"); return }
                val n = Sys.boost(ctx)
                Monitor.kick(ctx)
                Toggles.say(ctx, if (n > 0) "RAM cleaned, $n apps stopped" else "RAM cleaned")
            }
            "touch" -> {
                if (!Root.isGranted()) { Toggles.say(ctx, "Root is needed for this"); return }
                Toggles.setTouches(!Toggles.touches(ctx))
            }
            "cpu" -> CpuOv.set(ctx, !CpuOv.on(ctx))
            "vol" -> Handler(Looper.getMainLooper()).post { VolumePanel.show(ctx.applicationContext) }
        }
    }
}

/** Shared parts of the tiles. */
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
}

/** CPU load and temperature as see-through text at the top of the screen. One tap on, one tap off. */
class CpuTile : BaseTile() {
    override fun refresh() {
        val on = CpuOv.on(this)
        paint("CPU usage", if (on) "On" else "Off", on, R.drawable.ic_tile_cpu)
    }

    override fun onClick() {
        val on = !CpuOv.on(this)
        CpuOv.set(this, on)
        refresh()
        val app = applicationContext
        if (on && !Settings.canDrawOverlays(app)) {
            // The overlay permission is normally granted through root at start. Try once more and say what is missing.
            Thread {
                Root.ok("appops set ${app.packageName} SYSTEM_ALERT_WINDOW allow")
                if (!Settings.canDrawOverlays(app)) Toggles.say(app, "Allow draw over other apps for Ashutool first")
                MonitorService.instance?.wakeSpeed()
            }.start()
        }
    }
}

/** Closes background apps and drops caches. Shows the free memory. */
class RamTile : BaseTile() {
    override fun refresh() {
        val s = Monitor.snap.value
        val free = (s.ramTotalMb - s.ramUsedMb).coerceAtLeast(0L) / 1024f
        val sub = if (busy) "Cleaning..." else if (s.ramTotalMb > 0L) String.format(Locale.US, "%.1f GB free", free) else "Tap to clean"
        paint("Clean RAM", sub, busy, R.drawable.ic_tile_ram)
    }

    override fun onClick() {
        if (busy) return
        busy = true
        refresh()
        val app = applicationContext
        Thread {
            try { QuickAct.run(app, "ram") } catch (_: Exception) {}
            busy = false
            main.postDelayed({ refresh() }, 1200)
        }.start()
    }
}

/** Show touches. The tile changes at once, the system follows a moment later. */
class TouchTile : BaseTile() {
    override fun refresh() {
        val on = Toggles.touches(this)
        paint("Show touches", if (on) "On" else "Off", on, R.drawable.ic_tile_touch)
    }

    override fun onClick() {
        val on = !Toggles.touches(this)
        paint("Show touches", if (on) "On" else "Off", on, R.drawable.ic_tile_touch)
        val app = applicationContext
        Thread {
            val ok = Toggles.setTouches(on)
            if (!ok) Toggles.say(app, "Root is needed for this tile")
            main.post { refresh() }
        }.start()
    }
}
