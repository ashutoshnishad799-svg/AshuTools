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
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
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

    /** The caller paints first, this only talks to the system. */
    fun setTouches(on: Boolean): Boolean = Root.ok("settings put system show_touches ${if (on) 1 else 0}")
}

/** The CPU panel on the side of the screen. Turning it on or off happens at once, on the main thread. */
object CpuOv {
    fun on(ctx: Context): Boolean = LockStore.bool(ctx, "cpu_ov", false)

    fun set(ctx: Context, on: Boolean) {
        val app = ctx.applicationContext
        LockStore.setBool(app, "cpu_ov", on)
        val run = Runnable {
            if (!CpuPanel.apply(app)) {
                LockStore.setBool(app, "cpu_ov", false)
                Toggles.say(app, "Allow draw over other apps for Ashutool, then try again")
                Thread { Root.ok("appops set ${app.packageName} SYSTEM_ALERT_WINDOW allow") }.start()
            }
            HomeWidgets.refreshTools(app)
        }
        if (Looper.myLooper() == Looper.getMainLooper()) run.run() else Handler(Looper.getMainLooper()).post(run)
    }
}

/** What a tool button of a widget or of the notification does. Call off the main thread. */
object QuickAct {
    fun run(ctx: Context, key: String) {
        when (key) {
            "net" -> {
                val want = NetMode.known(ctx) != true
                HomeWidgets.force("net", want)
                HomeWidgets.refreshTools(ctx)
                IslandHub.flashNet(ctx, want)
                NetMode.apply(ctx, want) { err ->
                    HomeWidgets.force("net", null)
                    if (err.isNotEmpty()) Toggles.say(ctx, "5G / 4G did not change: ${err.take(70)}")
                    HomeWidgets.refreshTools(ctx)
                }
            }
            "ram" -> {
                if (!Root.isGranted()) { Toggles.say(ctx, "Root is needed for this"); return }
                HomeWidgets.setFlash("ram", "Clearing...")
                HomeWidgets.refreshTools(ctx)
                val n = Sys.boost(ctx)
                Monitor.kick(ctx)
                HomeWidgets.setFlash("ram", "Cleared")
                HomeWidgets.refreshTools(ctx)
                Toggles.say(ctx, if (n > 0) "RAM cleaned, $n apps stopped" else "RAM cleaned")
                Handler(Looper.getMainLooper()).postDelayed({
                    HomeWidgets.setFlash("ram", null)
                    HomeWidgets.refreshTools(ctx)
                }, 2500)
            }
            "touch" -> {
                if (!Root.isGranted()) { Toggles.say(ctx, "Root is needed for this"); return }
                val want = !Toggles.touches(ctx)
                HomeWidgets.force("touch", want)
                HomeWidgets.refreshTools(ctx)
                Toggles.setTouches(want)
                HomeWidgets.force("touch", null)
            }
            "cpu" -> CpuOv.set(ctx, !CpuOv.on(ctx))
            "screenoff" -> ScreenCtl.off(ctx)
            "m_prev" -> MusicCtl.prev(ctx)
            "m_play" -> MusicCtl.playPause(ctx)
            "m_next" -> MusicCtl.next(ctx)
            "torch" -> {
                Torch.init(ctx)
                val want = !Torch.on
                HomeWidgets.force("torch", want)
                HomeWidgets.refreshTools(ctx)
                val ok = Torch.set(ctx, want)
                HomeWidgets.force("torch", null)
                if (!ok) Toggles.say(ctx, "This phone has no flashlight to switch")
                HomeWidgets.refreshTools(ctx)
            }
            "rotate" -> {
                if (!Root.isGranted()) { Toggles.say(ctx, "Root is needed for this"); return }
                val want = !RotateCtl.on(ctx)
                HomeWidgets.force("rotate", want)
                HomeWidgets.refreshTools(ctx)
                RotateCtl.set(want)
                HomeWidgets.force("rotate", null)
                HomeWidgets.refreshTools(ctx)
            }
            "vol" -> Handler(Looper.getMainLooper()).post { VolumePanel.show(ctx.applicationContext) }
            "calprev" -> HomeWidgets.calendarStep(ctx, -1)
            "calnext" -> HomeWidgets.calendarStep(ctx, 1)
            "caltoday" -> HomeWidgets.calendarStep(ctx, 0)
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

/** CPU usage on the side of the screen: one tap on, one tap off, at once. */
class CpuTile : BaseTile() {
    override fun refresh() {
        val on = CpuOv.on(this)
        paint("CPU usage", if (on) "On" else "Off", on, R.drawable.ic_tile_cpu)
    }

    override fun onClick() {
        CpuOv.set(this, !CpuOv.on(this))
        refresh()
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
            HomeWidgets.refreshTools(app)
            main.post { refresh() }
        }.start()
    }
}
