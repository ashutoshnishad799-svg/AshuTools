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

/**
 * Keeps Ashutool alive after you swipe it away from the recent apps.
 *
 * Many phones treat a swipe as a force stop. That ends the monitor service, the notification, the app lock and the island,
 * and it can even take Ashutool out of the accessibility list. Nothing inside the app can undo that, because the app is gone.
 *
 * So a very small shell loop is started through root, outside the app. It sleeps almost all of the time (one short check
 * every 15 seconds, no wake lock, nothing while the phone is in deep sleep) and uses no memory worth speaking of. When it
 * sees that the app is gone it starts the monitor service again, and it puts the accessibility service back into the list,
 * unless you switched that off yourself. The loop ends by itself when Ashutool is uninstalled, and the switch
 * "Keep running after the app is closed" ends it too.
 */
object Watchdog {
    private const val DIR = "/data/local/tmp"
    private const val FLAG = "$DIR/.ashu_wd"
    private const val A11Y = "$DIR/.ashu_a11y"
    private const val PIDF = "$DIR/.ashu_wd.pid"
    private const val SCRIPT = "$DIR/.ashu_wd.sh"

    private fun script(pkg: String): List<String> = listOf(
        "echo \$\$ > $PIDF",
        "P=$pkg",
        "ID=$pkg/$pkg.AshuAccessibility",
        "while [ -e $FLAG ]; do",
        "  sleep 15",
        "  command -v pidof >/dev/null 2>&1 || continue",
        "  if [ -z \"\$(pidof \$P)\" ]; then",
        "    pm path \$P >/dev/null 2>&1 || exit 0",
        "    if [ -e $A11Y ]; then",
        "      cur=\$(settings get secure enabled_accessibility_services)",
        "      case \"\$cur\" in",
        "        *\"\$ID\"*) ;;",
        "        \"\"|null) settings put secure enabled_accessibility_services \"\$ID\"; settings put secure accessibility_enabled 1 ;;",
        "        *) settings put secure enabled_accessibility_services \"\$cur:\$ID\"; settings put secure accessibility_enabled 1 ;;",
        "      esac",
        "    fi",
        "    am start-foreground-service -n \$P/.MonitorService >/dev/null 2>&1",
        "  fi",
        "done"
    )

    /** True while the loop runs. The loop writes its own process id, and the id is checked against the command line. */
    private fun running(): Boolean =
        Root.run("p=\$(cat $PIDF 2>/dev/null); [ -n \"\$p\" ] && tr '\\0' ' ' < /proc/\$p/cmdline 2>/dev/null | grep -q ashu_wd && echo y")
            .firstOrNull()?.trim() == "y"

    /** Tells the loop whether it should bring the accessibility service back. Run off the main thread. */
    fun syncFlags(ctx: Context) {
        if (Root.a11yWanted(ctx)) Root.run("touch $A11Y") else Root.run("rm -f $A11Y")
    }

    /** Starts the loop if it is not running. Run off the main thread. */
    fun ensure(ctx: Context) {
        if (!LockStore.bool(ctx, "keep_alive", true)) { stop(); return }
        if (!Root.isGranted()) return
        syncFlags(ctx)
        if (running()) return
        val lines = script(ctx.packageName).joinToString(" ") { Root.q(it) }
        Root.ok(
            "rm -f $SCRIPT",
            "printf '%s\\n' $lines > $SCRIPT",
            "chmod 755 $SCRIPT",
            "touch $FLAG",
            "nohup sh $SCRIPT >/dev/null 2>&1 &"
        )
    }

    /** Ends the loop. It notices within 15 seconds. */
    fun stop() {
        Root.run("rm -f $FLAG $A11Y")
    }

    /** Called when the switch changes. */
    fun sync(ctx: Context) {
        if (LockStore.bool(ctx, "keep_alive", true)) ensure(ctx) else stop()
    }
}
