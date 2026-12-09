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
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import java.util.Locale

/** Tool buttons on the live notification. Android shows at most three. Only tools a ROM does not have. */
object NoticeKit {
    const val DEFAULT = "ram"

    /** What can be chosen for the buttons. */
    val CHOICES = listOf("ram", "cpu", "net", "screenoff", "torch")

    fun list(ctx: Context): List<String> =
        LockStore.str(ctx, "na_list", DEFAULT).split(",").filter { it in CHOICES }.take(3)

    fun addActions(ctx: Context, nb: NotificationCompat.Builder) {
        for (k in list(ctx)) {
            val a = HomeWidgets.action(k) ?: continue
            nb.addAction(0, a.label, HomeWidgets.actionPi(ctx, k))
        }
    }
}

/**
 * A second notification for the processor: the temperature and load in the title, every core with its speed, and the
 * hottest sensors. Off by default, switched on in Alerts, and it has its own Off button. It is refreshed together with
 * the live notification, so it costs nothing extra.
 */
object CpuNotice {
    const val CHANNEL = "cpu_live"
    const val ID = 1003

    /** Its own key. ("n_cpu" is the CPU load line of the live notification.) */
    const val KEY = "cn_on"

    fun on(ctx: Context): Boolean = LockStore.bool(ctx, KEY, false)

    fun cancel(ctx: Context) {
        try { ctx.getSystemService(NotificationManager::class.java).cancel(ID) } catch (_: Exception) {}
    }

    private fun ghz(khz: Int): String = String.format(Locale.US, "%.2f GHz", khz / 1_000_000f)

    fun update(ctx: Context, nm: NotificationManager, s: Snap) {
        if (!on(ctx)) { nm.cancel(ID); return }
        if (s.ramTotalMb == 0L) return  // nothing was measured yet, so there is nothing to show
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "CPU temperature", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })

        val online = s.cores.filter { it.online }
        val top = online.maxOfOrNull { it.khz } ?: 0
        val title = if (s.cpuTemp > 0f) "CPU ${s.cpuTemp.toInt()}\u00B0C \u2022 ${s.cpu.toInt()}% load" else "CPU ${s.cpu.toInt()}% load"
        val line1 = "${online.size} of ${s.cores.size} cores on" + if (top > 0) " \u2022 up to ${ghz(top)}" else ""

        val body = StringBuilder(line1)
        for (p in s.cores.chunked(2)) {
            body.append('\n')
            body.append(p.joinToString("     ") { c -> "Core ${c.id}  " + if (c.online) ghz(c.khz) else "off" })
        }
        val hot = s.zones.sortedByDescending { it.second }.take(3)
        if (hot.isNotEmpty()) body.append("\nHot: ").append(hot.joinToString(" \u2022 ") { "${it.first.take(14)} ${it.second.toInt()}\u00B0C" })

        val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val off = PendingIntent.getBroadcast(
            ctx, 31, Intent(ctx, CpuNoticeOffReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val b = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_bolt)
            .setContentTitle(title)
            .setContentText(line1)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body.toString()))
            .setContentIntent(open)
            .addAction(0, "Turn off", off)
            .setColor(0xFFFF8A3D.toInt())
            .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
        if (s.gov.isNotEmpty() && s.gov != "-") b.setSubText(s.gov)
        nm.notify(ID, b.build())
    }
}

/** The Turn off button of the CPU notification. */
class CpuNoticeOffReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        LockStore.setBool(c, CpuNotice.KEY, false)
        CpuNotice.cancel(c)
    }
}
