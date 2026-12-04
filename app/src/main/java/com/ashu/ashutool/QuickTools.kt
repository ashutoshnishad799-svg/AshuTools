/*
 * Ashutool - root toolkit for custom ROMs
 * Copyright (C) 2026 Ashutosh Nishad
 * Telegram: @ashutosh_07x (https://t.me/ashutosh_07x)
 *
 * Free software under the GNU GPL v3.0 or later, with the attribution terms in NOTICE.
 * Keep this header and the author credit in every copy and modified version.
 */

package com.ashu.ashutool

import android.accessibilityservice.AccessibilityService
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.quicksettings.TileService
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * Screen off, torch and auto-rotate: three small tools that live in the app, on the home screen as widgets, in the
 * quick settings panel (control center) as tiles, and as buttons on the tools widgets and the live notification.
 */

/** The flashlight. The state follows the system, so it is right even when another app switches the torch. */
object Torch {
    @Volatile var on = false
    @Volatile private var started = false
    @Volatile private var camId: String? = null

    fun init(ctx: Context) {
        if (started) return
        started = true
        val app = ctx.applicationContext
        try {
            val cm = app.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            camId = cm.cameraIdList.firstOrNull { id ->
                val ch = cm.getCameraCharacteristics(id)
                ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    ch.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            } ?: cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            cm.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    if (cameraId != camId) return
                    on = enabled
                    try { HomeWidgets.refreshTools(app) } catch (_: Exception) {}
                    try { TileService.requestListeningState(app, ComponentName(app, TorchTile::class.java)) } catch (_: Exception) {}
                }
            }, Handler(Looper.getMainLooper()))
        } catch (_: Exception) {
            started = false
        }
    }

    fun set(ctx: Context, want: Boolean): Boolean {
        init(ctx)
        val id = camId ?: return false
        return try {
            val cm = ctx.applicationContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            cm.setTorchMode(id, want)
            on = want
            true
        } catch (e: Exception) { false }
    }

    fun toggle(ctx: Context): Boolean = set(ctx, !on)
}

/** Turns the screen off. Root does it in one key press. Without root the accessibility service locks the screen. */
object ScreenCtl {
    fun off(ctx: Context): Boolean {
        if (Root.isGranted() && Root.ok("input keyevent 223")) return true
        if (Build.VERSION.SDK_INT >= 28) {
            val svc = AshuAccessibility.instance
            if (svc != null) return svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
        }
        Toggles.say(ctx, "Root or the instant lock service is needed to turn the screen off")
        return false
    }
}

/** Auto-rotate on or off. Needs root, because Android keeps this setting for apps with a special permission. */
object RotateCtl {
    fun on(ctx: Context): Boolean = try {
        Settings.System.getInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
    } catch (e: Exception) { false }

    fun set(want: Boolean): Boolean = Root.ok("settings put system accelerometer_rotation ${if (want) 1 else 0}")
}

// ------------------------------------------------------------------- tiles

/** Screen off, as a quick settings tile. One tap and the screen is off. */
class ScreenOffTile : BaseTile() {
    override fun refresh() { paint("Screen off", "Tap to lock", false, R.drawable.ic_tile_screenoff) }

    override fun onClick() {
        val app = applicationContext
        Thread { ScreenCtl.off(app) }.start()
    }
}

/** The torch, as a tile that follows the real state. */
class TorchTile : BaseTile() {
    override fun refresh() {
        Torch.init(this)
        paint("Torch", if (Torch.on) "On" else "Off", Torch.on, R.drawable.ic_tile_torch)
    }

    override fun onClick() {
        val app = applicationContext
        val want = !Torch.on
        paint("Torch", if (want) "On" else "Off", want, R.drawable.ic_tile_torch)
        Thread {
            val ok = Torch.set(app, want)
            if (!ok) Toggles.say(app, "This phone has no flashlight to switch")
            HomeWidgets.refreshTools(app)
            main.post { refresh() }
        }.start()
    }
}

/** Auto-rotate as a tile. */
class RotateTile : BaseTile() {
    override fun refresh() {
        val on = RotateCtl.on(this)
        paint("Auto-rotate", if (on) "On" else "Locked", on, R.drawable.ic_tile_rotate)
    }

    override fun onClick() {
        val want = !RotateCtl.on(this)
        paint("Auto-rotate", if (want) "On" else "Locked", want, R.drawable.ic_tile_rotate)
        val app = applicationContext
        Thread {
            val ok = RotateCtl.set(want)
            if (!ok) Toggles.say(app, "Root is needed for this tile")
            HomeWidgets.refreshTools(app)
            main.post { refresh() }
        }.start()
    }
}

// ----------------------------------------------------------------- widgets

/** One-button home screen widgets. Each one asks for its look like the others, see [WidgetConfigActivity]. */
class ScreenOffWidget : AshuWidget("screenoff")
class TorchWidget : AshuWidget("torch")
class RotateWidget : AshuWidget("rotate")
class BoostWidget : AshuWidget("boost")

// ------------------------------------------------------------- in the app

/** The tools shown in the Quick tools card. The user picks them in Customize home. */
object QuickTools {
    val DEFAULT = listOf("screenoff", "torch", "ram", "net", "rotate", "touch", "cpu", "vol")

    /** Every tool that can be shown. */
    val ALL: List<String> get() = HomeWidgets.POOL.map { it.key }.filter { it != "app" }

    fun keys(ctx: Context): List<String> {
        val raw = LockStore.str(ctx, "qt_keys", DEFAULT.joinToString(","))
        return raw.split(",").filter { it in ALL }.distinct().take(12)
    }

    fun setKeys(ctx: Context, l: List<String>) = LockStore.setStr(ctx, "qt_keys", l.joinToString(","))

    fun icon(key: String): ImageVector = when (key) {
        "screenoff" -> Icons.Outlined.ScreenLockPortrait
        "torch" -> Icons.Outlined.FlashOn
        "ram" -> Icons.Outlined.Bolt
        "net" -> Icons.Outlined.SignalCellularAlt
        "rotate" -> Icons.Outlined.ScreenRotation
        "touch" -> Icons.Outlined.TouchApp
        "cpu" -> Icons.Outlined.Memory
        "vol" -> Icons.Outlined.VolumeUp
        else -> Icons.Outlined.Settings
    }
}

@Composable
fun QuickToolsCard() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val keys = remember { QuickTools.keys(ctx) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { Torch.init(ctx) }
    WhileVisible { while (true) { delay(1200); tick++ } }
    val states = remember(tick) { keys.map { HomeWidgets.stateOf(ctx, it) } }
    Glass {
        SectionTitle("Quick tools", "tap to use")
        if (keys.isEmpty()) Hint("No tools chosen. Pick some in Customize home.")
        keys.withIndex().toList().chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { (i, key) ->
                    val on = states.getOrNull(i) == true
                    Column(
                        Modifier.weight(1f).bounceClick {
                            tick++
                            scope.launch(Dispatchers.IO) {
                                try { QuickAct.run(ctx.applicationContext, key) } catch (_: Exception) {}
                                tick++
                            }
                        },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier.size(52.dp).clip(RoundedCornerShape(Palette.r(18.dp))).background(if (on) Accent else Surf2),
                            contentAlignment = Alignment.Center
                        ) { Icon(QuickTools.icon(key), null, tint = if (on) Ink else TextHi, modifier = Modifier.size(24.dp)) }
                        Text(
                            HomeWidgets.action(key)?.label ?: key, color = if (on) TextHi else TextLo, fontSize = 11.sp,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1,
                            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Puts a widget on the home screen, or a tile in the quick settings panel, with one tap where the phone allows it. */
object Pinning {
    fun widget(ctx: Context, cls: Class<*>): Boolean = try {
        val mgr = AppWidgetManager.getInstance(ctx)
        if (Build.VERSION.SDK_INT >= 26 && mgr.isRequestPinAppWidgetSupported) mgr.requestPinAppWidget(ComponentName(ctx, cls), null, null) else false
    } catch (e: Exception) { false }

    /** Android 13 and newer ask the person, then add the tile. Older phones do it by hand, see the hint on the page. */
    fun tile(ctx: Context, cls: Class<*>, label: String, icon: Int): Boolean {
        if (Build.VERSION.SDK_INT < 33) return false
        return try {
            val sbm = ctx.getSystemService(android.app.StatusBarManager::class.java)
            sbm.requestAddTileService(
                ComponentName(ctx, cls), label, android.graphics.drawable.Icon.createWithResource(ctx, icon), ctx.mainExecutor
            ) { _ -> }
            true
        } catch (e: Exception) { false }
    }
}
