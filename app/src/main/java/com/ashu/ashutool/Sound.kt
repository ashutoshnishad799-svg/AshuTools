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
import android.os.Build
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.telephony.TelephonyManager
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Ring, vibrate and silent in one switch. A tap goes to the next one: ring, vibrate, silent, and ring again.
 * It talks to the audio service directly, so it is instant and needs no root. Silent needs Do Not Disturb access on
 * newer Android. Ashutool gets it through root once, only if the system asks for it.
 */
object Ringer {
    const val SILENT = AudioManager.RINGER_MODE_SILENT
    const val VIBRATE = AudioManager.RINGER_MODE_VIBRATE
    const val NORMAL = AudioManager.RINGER_MODE_NORMAL

    fun mode(ctx: Context): Int =
        try { ctx.getSystemService(AudioManager::class.java).ringerMode } catch (e: Exception) { NORMAL }

    /** Ring, then vibrate, then silent, then ring. */
    fun next(cur: Int): Int = when (cur) {
        NORMAL -> VIBRATE
        VIBRATE -> SILENT
        else -> NORMAL
    }

    fun label(mode: Int): String = when (mode) { SILENT -> "Silent"; VIBRATE -> "Vibrate"; else -> "Ring" }

    /** Bell with a cross for silent, a vibrating phone for vibrate, a plain bell for ring. */
    fun icon(mode: Int): ImageVector = when (mode) {
        SILENT -> Icons.Outlined.NotificationsOff
        VIBRATE -> Icons.Outlined.Vibration
        else -> Icons.Outlined.Notifications
    }

    /** Instant, no root. False when the system refused. */
    fun set(ctx: Context, mode: Int): Boolean = try {
        val am = ctx.getSystemService(AudioManager::class.java)
        am.ringerMode = mode
        am.ringerMode == mode
    } catch (e: Exception) { false }

    /** Slower fallback for a system that asks for Do Not Disturb access. Run it off the main thread. */
    fun setWithRoot(ctx: Context, mode: Int): Boolean {
        Root.ok("cmd notification allow_dnd ${ctx.packageName}")
        return set(ctx, mode)
    }

    /** One tap. Returns the mode the screen should show now. */
    fun cycle(ctx: Context, onFixed: (Int) -> Unit = {}): Int {
        val to = next(mode(ctx))
        if (!set(ctx, to)) {
            val app = ctx.applicationContext
            Thread {
                setWithRoot(app, to)
                Handler(Looper.getMainLooper()).post { onFixed(mode(app)) }
            }.start()
        }
        return to
    }
}

private class VolCh(val stream: Int, val label: String, val icon: ImageVector, val mutedIcon: ImageVector)

/**
 * The Ashutool volume panel, drawn like the one in OxygenOS. It opens from the quick settings tile, the Home page and the
 * game sidebar. Small is one tall slider. Medium is the same slider with a round "more" button under it, and the button opens
 * every volume on a frosted full screen with a Settings button. Big opens every volume at once.
 * It sits on the left or right edge, follows the volume keys while it is open and closes by itself.
 */
object VolumePanel {
    private const val PILL_W = 50
    private const val PILL_H = 196
    private const val MORE_GAP = 8

    private val main = Handler(Looper.getMainLooper())
    private var overlay: Overlay? = null
    private var touch by mutableIntStateOf(0)
    private var closing by mutableStateOf(false)
    @Volatile private var open = false

    val isOpen: Boolean get() = open

    /** From a quick settings tile: the panel of tiles is closed first, or the volume panel would be behind it. */
    fun fromTile(ctx: Context) {
        val app = ctx.applicationContext
        Thread {
            Root.run("cmd statusbar collapse")
            try { Thread.sleep(170) } catch (_: InterruptedException) {}
            main.post { show(app) }
        }.start()
    }

    fun show(ctx: Context) {
        val app = ctx.applicationContext
        present(app, LockStore.int(app, "vp_size", 1).coerceIn(0, 2) == 2, false)
    }

    /** Every volume on a full screen. Called by the "more" button. */
    private fun expand(app: Context) = present(app, true, true)

    private fun present(app: Context, all: Boolean, force: Boolean) {
        if (!Settings.canDrawOverlays(app)) { toast(app, "Allow draw over other apps first"); return }
        val ov = overlay ?: Overlay(app).also { overlay = it }
        touch++
        if (ov.isShown && !closing && !force) return
        closing = false
        val d = app.resources.displayMetrics.density
        val mode = LockStore.int(app, "vp_size", 1).coerceIn(0, 2)
        val side = LockStore.int(app, "vp_side", 1).coerceIn(0, 1)
        val (_, sh) = screenSize(app)
        val inCall = Calls.state == TelephonyManager.CALL_STATE_OFFHOOK
        val lp: WindowManager.LayoutParams
        if (all) {
            lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )
            lp.gravity = Gravity.CENTER
            Glassy.blur(app, lp, 30)
        } else {
            val w = ((PILL_W + 14) * d).toInt()
            val h = ((PILL_H + (if (mode == 0) 0 else MORE_GAP + PILL_W) + 16) * d).toInt()
            lp = WindowManager.LayoutParams(
                w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )
            lp.gravity = (if (side == 0) Gravity.START else Gravity.END) or Gravity.TOP
            lp.x = (6 * d).toInt()
            lp.y = (sh * 0.17f).toInt()
        }
        open = true
        ov.show(lp, onOutside = { hide() }) { Content(app, side, mode, inCall, all) }
        if (!ov.isShown) open = false
    }

    fun hide() {
        val ov = overlay ?: return
        if (!ov.isShown || closing) return
        closing = true
        main.postDelayed({
            if (closing) { ov.remove(); closing = false; open = false }
        }, 240)
    }

    private fun media() = VolCh(AudioManager.STREAM_MUSIC, "Media", Icons.Outlined.VolumeUp, Icons.Outlined.VolumeOff)
    private fun ring() = VolCh(AudioManager.STREAM_RING, "Ring", Icons.Outlined.MusicNote, Icons.Outlined.MusicOff)
    private fun alerts() = VolCh(AudioManager.STREAM_NOTIFICATION, "Notification", Icons.Outlined.Notifications, Icons.Outlined.NotificationsOff)
    private fun alarm() = VolCh(AudioManager.STREAM_ALARM, "Alarm", Icons.Outlined.Alarm, Icons.Outlined.AlarmOff)
    private fun call() = VolCh(AudioManager.STREAM_VOICE_CALL, "Call", Icons.Outlined.Call, Icons.Outlined.VolumeOff)

    private fun openSettings(ctx: Context) {
        try {
            ctx.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {}
    }

    @Composable
    private fun Content(ctx: Context, side: Int, mode: Int, inCall: Boolean, all: Boolean) {
        val am = remember { ctx.getSystemService(AudioManager::class.java) }
        val chans = remember(inCall, all) {
            if (all) (if (inCall) listOf(call(), media(), ring(), alarm()) else listOf(media(), ring(), alerts(), alarm()))
            else listOf(if (inCall) call() else media())
        }
        val vols = remember { mutableStateMapOf<Int, Float>() }
        val dragging = remember { mutableStateMapOf<Int, Boolean>() }
        var ringer by remember { mutableIntStateOf(Ringer.mode(ctx)) }
        val seconds = LockStore.int(ctx, "vp_secs", 4).coerceIn(2, 12)

        LaunchedEffect(Unit) {
            while (true) {
                for (c in chans) {
                    if (dragging[c.stream] != true) {
                        val mx = am.getStreamMaxVolume(c.stream).coerceAtLeast(1)
                        vols[c.stream] = am.getStreamVolume(c.stream).toFloat() / mx
                    }
                }
                ringer = Ringer.mode(ctx)
                delay(200)
            }
        }
        // Close by itself after a few quiet seconds. Any touch or volume change starts the count again.
        LaunchedEffect(touch) {
            delay(seconds * (if (all) 3000L else 1000L))
            hide()
        }
        val out by animateFloatAsState(if (closing) 0f else 1f, tween(220, easing = FastOutSlowInEasing), label = "vpOut")
        var shown by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { shown = true }
        val inn by animateFloatAsState(if (shown) 1f else 0f, tween(320, easing = FastOutSlowInEasing), label = "vpIn")
        val k = out * inn

        val change: (VolCh, Float) -> Unit = { c, f ->
            dragging[c.stream] = true
            vols[c.stream] = f
            touch++
            try {
                val mx = am.getStreamMaxVolume(c.stream).coerceAtLeast(1)
                am.setStreamVolume(c.stream, (f * mx + 0.5f).toInt().coerceIn(0, mx), 0)
            } catch (_: Exception) {}
        }

        if (!all) {
            val c = chans[0]
            val dir = if (side == 0) -1f else 1f
            Column(
                Modifier.fillMaxSize().padding(horizontal = 7.dp, vertical = 8.dp)
                    .graphicsLayer { alpha = k; translationX = (1f - k) * 40f * dir },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Pill(
                    vols[c.stream] ?: 0f, false, PILL_W.dp, PILL_H.dp, if ((vols[c.stream] ?: 0f) <= 0f) c.mutedIcon else c.icon, false,
                    onChange = { f -> change(c, f) }, onDone = { dragging[c.stream] = false }, onIcon = null
                )
                if (mode != 0) {
                    Spacer(Modifier.height(MORE_GAP.dp))
                    Box(
                        Modifier.size(PILL_W.dp).clip(CircleShape).background(Color.White)
                            .pointerInput(Unit) { detectTapGestures { expand(ctx) } },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Outlined.MoreHoriz, "All volumes", tint = Color(0xFF3F454B), modifier = Modifier.size(24.dp)) }
                }
            }
        } else {
            val blurOn = Build.VERSION.SDK_INT >= 31 && Palette.realBlur
            val top = Color(0xFF2A444C).copy(alpha = if (blurOn) 0.55f else 0.92f)
            val bottom = Color(0xFF16262C).copy(alpha = if (blurOn) 0.70f else 0.96f)
            Box(
                Modifier.fillMaxSize().graphicsLayer { alpha = k }
                    .background(Brush.verticalGradient(listOf(top, bottom)))
                    .pointerInput(Unit) { detectTapGestures { hide() } }
            ) {
                Column(
                    Modifier.fillMaxSize().padding(top = 92.dp, bottom = 52.dp)
                        .graphicsLayer { val sc = 0.96f + 0.04f * k; scaleX = sc; scaleY = sc },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Outlined.VolumeUp, null, tint = Color.White, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("System volume", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.weight(1f))
                    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        chans.forEach { c ->
                            val ringLike = c.stream == AudioManager.STREAM_RING || c.stream == AudioManager.STREAM_NOTIFICATION
                            val muted = ringLike && ringer != Ringer.NORMAL
                            val frac = vols[c.stream] ?: 0f
                            Column(Modifier.width(76.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Pill(
                                    frac, muted, PILL_W.dp, PILL_H.dp, if (muted || frac <= 0f) c.mutedIcon else c.icon, true,
                                    onChange = { f -> change(c, f) }, onDone = { dragging[c.stream] = false },
                                    onIcon = if (c.stream == AudioManager.STREAM_RING) ({ touch++; ringer = Ringer.cycle(ctx) { ringer = it } }) else null
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    if (c.stream == AudioManager.STREAM_RING && ringer == Ringer.VIBRATE) "Vibrate" else c.label,
                                    color = Color.White, fontSize = 13.sp, maxLines = 1, softWrap = false
                                )
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Column(
                        Modifier.pointerInput(Unit) { detectTapGestures { openSettings(ctx); hide() } },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier.size(56.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Outlined.Settings, "Settings", tint = Color.White, modifier = Modifier.size(26.dp)) }
                        Spacer(Modifier.height(8.dp))
                        Text("Settings", color = Color.White, fontSize = 15.sp)
                    }
                }
            }
        }
    }

    /** One tall pill. The white part rises from the bottom with the volume and carries the icon. */
    @Composable
    private fun Pill(
        frac: Float, muted: Boolean, w: Dp, h: Dp, icon: ImageVector, wide: Boolean,
        onChange: (Float) -> Unit, onDone: () -> Unit, onIcon: (() -> Unit)?
    ) {
        val change by rememberUpdatedState(onChange)
        val done by rememberUpdatedState(onDone)
        val f by animateFloatAsState(if (muted) 0f else frac.coerceIn(0f, 1f), tween(110), label = "vf")
        val shape = RoundedCornerShape(w / 2)
        val track = if (wide) Brush.verticalGradient(listOf(Color(0xFF3E5A63).copy(alpha = 0.62f), Color(0xFF263B42).copy(alpha = 0.82f)))
        else Brush.verticalGradient(listOf(Color(0xFF58676F).copy(alpha = 0.90f), Color(0xFF424F57).copy(alpha = 0.94f)))
        val fillH = if (f <= 0.004f) 0.dp else w + (h - w) * f
        Box(
            Modifier.size(w, h).clip(shape).background(track)
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { o -> change(1f - (o.y / size.height).coerceIn(0f, 1f)) },
                        onDragEnd = { done() },
                        onDragCancel = { done() },
                        onVerticalDrag = { c, _ -> c.consume(); change(1f - (c.position.y / size.height).coerceIn(0f, 1f)) }
                    )
                }
                .pointerInput(Unit) {
                    detectTapGestures { o -> change(1f - (o.y / size.height).coerceIn(0f, 1f)); done() }
                }
        ) {
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(fillH).background(Color.White))
            Box(
                Modifier.align(Alignment.BottomCenter).size(w)
                    .then(if (onIcon != null) Modifier.pointerInput(Unit) { detectTapGestures { onIcon() } } else Modifier),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon, null, tint = if (f > 0.004f) Color(0xFF4B5258) else Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.size(w * 0.46f)
                )
            }
        }
    }
}
