/*
 * Ashutool - root toolkit for custom ROMs
 * Copyright (C) 2026 Ashutosh Nishad
 * Telegram: @ashutosh_07x (https://t.me/ashutosh_07x)
 *
 * Free software under the GNU GPL v3.0 or later, with the attribution terms in NOTICE.
 * Keep this header and the author credit in every copy and modified version.
 */

package com.ashu.ashutool

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * A slider with a minus and a plus button, so a value can also be changed one step at a time.
 * Tap a button for one step. Press and hold it to keep going. [onChange] is called for every step,
 * [onDone] once when the finger lifts, which is the moment to save the value.
 */
@Composable
fun StepSlider(
    value: Float, lo: Float, hi: Float,
    onChange: (Float) -> Unit, onDone: () -> Unit,
    modifier: Modifier = Modifier, step: Float = 1f
) {
    val now by rememberUpdatedState(value)
    val change by rememberUpdatedState(onChange)
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        StepBtn("\u2212", { change((now - step).coerceIn(lo, hi)) }, onDone)
        Slider(
            value = value.coerceIn(lo, hi), onValueChange = onChange, valueRange = lo..hi,
            onValueChangeFinished = onDone,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent, inactiveTrackColor = Tint.copy(alpha = 0.15f))
        )
        StepBtn("+", { change((now + step).coerceIn(lo, hi)) }, onDone)
    }
}

@Composable
private fun StepBtn(label: String, onStep: () -> Unit, onDone: () -> Unit) {
    val stepNow by rememberUpdatedState(onStep)
    val doneNow by rememberUpdatedState(onDone)
    Box(
        Modifier.size(38.dp).clip(CircleShape).background(Surf2).border(1.dp, Line, CircleShape)
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    stepNow()
                    coroutineScope {
                        val job = launch {
                            delay(450L)
                            while (true) { stepNow(); delay(70L) }
                        }
                        tryAwaitRelease()
                        job.cancel()
                    }
                    doneNow()
                })
            },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = TextHi, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

/**
 * Bars for a short list of numbers, for example the battery used in each of the last 24 hours.
 * The last bar is the newest.
 */
@Composable
fun BarChart(
    values: List<Float>, grad: Grad,
    modifier: Modifier = Modifier.fillMaxWidth().height(110.dp), maxV: Float? = null
) {
    val gridC = Tint.copy(alpha = 0.08f)
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        for (i in 0..2) {
            val y = h * i / 2f
            drawLine(gridC, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
        }
        if (values.isEmpty()) return@Canvas
        val top = (maxV ?: values.max()).coerceAtLeast(1f)
        val gap = 3.dp.toPx()
        val bw = ((w - gap * (values.size - 1)) / values.size).coerceAtLeast(1f)
        values.forEachIndexed { i, v ->
            val bh = (v / top).coerceIn(0f, 1f) * h
            if (bh > 0.5f) {
                drawRoundRect(
                    Brush.verticalGradient(listOf(grad.a, grad.b), startY = h - bh, endY = h),
                    Offset(i * (bw + gap), h - bh), Size(bw, bh), CornerRadius(bw / 3f)
                )
            }
        }
    }
}

/** Screen on time for each of the last hours, from the screen events Android keeps. Needs usage access. */
object ScreenStats {
    private const val EV_ON = 15
    private const val EV_OFF = 16
    private const val H = 3_600_000L

    /** Minutes of screen on in each of the last [hours] hours, oldest first. Empty without usage access. Blocks, run it off the main thread. */
    fun perHour(ctx: Context, hours: Int = 24): List<Float> {
        return try {
            if (!Usage.hasAccess(ctx)) return emptyList()
            val now = System.currentTimeMillis()
            val from = now - hours * H
            val usm = ctx.getSystemService(UsageStatsManager::class.java)
            // Start a few hours early, so the state at the start of the range is known
            val ev = usm.queryEvents(from - 6 * H, now) ?: return emptyList()
            val out = FloatArray(hours)
            val e = UsageEvents.Event()
            var on = false
            var since = from
            fun add(a: Long, b: Long) {
                var t = maxOf(a, from)
                val end = minOf(b, now)
                while (t < end) {
                    val idx = ((t - from) / H).toInt().coerceIn(0, hours - 1)
                    val binEnd = from + (idx + 1) * H
                    val seg = minOf(end, binEnd) - t
                    out[idx] += seg / 60_000f
                    t += seg.coerceAtLeast(1L)
                }
            }
            while (ev.hasNextEvent()) {
                ev.getNextEvent(e)
                val type = e.eventType
                if (type != EV_ON && type != EV_OFF) continue
                val ts = e.timeStamp
                if (type == EV_ON && !on) { on = true; since = ts }
                else if (type == EV_OFF && on) { on = false; add(since, ts) }
            }
            if (on) add(since, now)
            out.toList()
        } catch (ex: Exception) { emptyList() }
    }
}
