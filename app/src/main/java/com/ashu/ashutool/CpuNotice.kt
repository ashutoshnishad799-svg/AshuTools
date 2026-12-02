/*
 * Ashutool - root toolkit for custom ROMs
 * Copyright (C) 2026 Ashutosh Nishad
 * Telegram: @ashutosh_07x (https://t.me/ashutosh_07x)
 *
 * Free software under the GNU GPL v3.0 or later, with the attribution terms in NOTICE.
 * Keep this header and the author credit in every copy and modified version.
 */

package com.ashu.ashutool

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import java.util.Locale

/** Tool buttons on the live notification. Android shows at most three. */
object NoticeKit {
    const val DEFAULT = "ram,torch,sound"

    fun list(ctx: Context): List<String> =
        LockStore.str(ctx, "na_list", DEFAULT).split(",").filter { it.isNotBlank() && it != "app" }.take(3)

    fun addActions(ctx: Context, nb: NotificationCompat.Builder) {
        for (k in list(ctx)) {
            val a = HomeWidgets.action(k) ?: continue
            nb.addAction(0, a.label, HomeWidgets.actionPi(ctx, k))
        }
    }
}

/**
 * A second notification for the processor, in the way of the battery one: the temperature and load in the title,
 * then every core with its speed, and the hottest sensors. Off by default. It is refreshed together with the live
 * notification, so it costs nothing extra.
 */
object CpuNotice {
    const val CHANNEL = "cpu_live"
    const val ID = 1003

    fun on(ctx: Context): Boolean = LockStore.bool(ctx, "n_cpu", false)

    fun cancel(ctx: Context) {
        try { ctx.getSystemService(NotificationManager::class.java).cancel(ID) } catch (_: Exception) {}
    }

    private fun ghz(khz: Int): String = String.format(Locale.US, "%.2f GHz", khz / 1_000_000f)

    fun update(ctx: Context, nm: NotificationManager, s: Snap) {
        if (!on(ctx)) { nm.cancel(ID); return }
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "CPU temperature", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })

        val online = s.cores.filter { it.online }
        val top = online.maxOfOrNull { it.khz } ?: 0
        val title = if (s.cpuTemp > 0f) "CPU ${s.cpuTemp.toInt()}°C · ${s.cpu.toInt()}% load" else "CPU ${s.cpu.toInt()}% load"
        val line1 = "${online.size} of ${s.cores.size} cores on" + if (top > 0) " · up to ${ghz(top)}" else ""

        val body = StringBuilder()
        body.append(line1)
        val pairs = s.cores.chunked(2)
        for (p in pairs) {
            body.append('\n')
            body.append(p.joinToString("     ") { c -> "Core ${c.id}  " + if (c.online) ghz(c.khz) else "off" })
        }
        val hot = s.zones.sortedByDescending { it.second }.take(3)
        if (hot.isNotEmpty()) {
            body.append("\nHot: ")
            body.append(hot.joinToString(" · ") { "${it.first.take(14)} ${it.second.toInt()}°C" })
        }

        val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val b = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_bolt)
            .setContentTitle(title)
            .setContentText(line1)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body.toString()))
            .setContentIntent(open)
            .setColor(0xFFFF8A3D.toInt())
            .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
        if (s.gov.isNotEmpty() && s.gov != "-") b.setSubText(s.gov)
        nm.notify(ID, b.build())
    }
}
