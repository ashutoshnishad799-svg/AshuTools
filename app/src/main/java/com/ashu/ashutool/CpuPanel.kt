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
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * CPU usage on the side of the screen: load, heat, and every core with its speed, as a small see-through panel that never
 * takes a touch. It is its own window, so it shows and goes away at once, with no loop and no service in between. While it
 * is shown the monitor samples at its quick speed, and when it is hidden that goes back.
 */
object CpuPanel {
    private var overlay: Overlay? = null
    private var boosted = false

    fun on(ctx: Context): Boolean = LockStore.bool(ctx, "cpu_ov", false)

    /** Makes the screen match the setting. Call on the main thread. False when the overlay permission is missing. */
    fun apply(ctx: Context): Boolean {
        val app = ctx.applicationContext
        if (!on(app)) { hide(); return true }
        if (!Settings.canDrawOverlays(app)) return false
        show(app)
        return overlay?.isShown == true
    }

    private fun show(app: Context) {
        val ov = overlay ?: Overlay(app).also { overlay = it }
        val d = app.resources.displayMetrics.density
        val (_, sh) = screenSize(app)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or (if (LockStore.int(app, "cpu_side", 1) == 0) Gravity.START else Gravity.END)
        lp.x = (6 * d).toInt()
        lp.y = (sh * 0.14f).toInt()
        Monitor.start(app)
        if (!boosted) { boosted = true; Monitor.boost = true }
        if (ov.isShown) ov.update(lp) else ov.show(lp) { Panel() }
    }

    fun hide() {
        overlay?.remove()
        if (boosted) { boosted = false; Monitor.boost = false }
    }

    @Composable
    private fun Panel() {
        val s by Monitor.snap.collectAsState()
        val shape = RoundedCornerShape(16.dp)
        val dim = Color(0xB3FFFFFF)
        Column(
            Modifier.width(150.dp).clip(shape).background(Color(0xB30B0F14)).border(1.dp, Color(0x33FFFFFF), shape).padding(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("CPU", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("${s.cpu.toInt()}%", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                if (s.cpuTemp > 0f) Text("  ${s.cpuTemp.toInt()}\u00B0C", color = Color(0xFFFFB86B), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(6.dp))
            for (c in s.cores) {
                val frac = if (c.maxKhz > 0) (c.khz.toFloat() / c.maxKhz).coerceIn(0f, 1f) else 0f
                Row(Modifier.padding(vertical = 1.5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${c.id}", color = dim, fontSize = 9.sp, modifier = Modifier.width(12.dp))
                    Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x33FFFFFF))) {
                        if (c.online) {
                            Box(
                                Modifier.fillMaxHeight().fillMaxWidth(frac)
                                    .background(if (frac > 0.85f) Color(0xFFFF8A3D) else Color(0xFF22D3EE))
                            )
                        }
                    }
                    Text(
                        if (c.online) "${c.khz / 1000}" else "off", color = if (c.online) Color.White else dim, fontSize = 9.sp,
                        textAlign = TextAlign.End, modifier = Modifier.width(34.dp)
                    )
                }
            }
            Spacer(Modifier.height(5.dp))
            val gov = if (s.gov.isNotEmpty() && s.gov != "-") s.gov + "  \u00B7  " else ""
            Text("${gov}RAM ${s.ramPct.toInt()}%", color = dim, fontSize = 9.sp, maxLines = 1)
        }
    }
}
