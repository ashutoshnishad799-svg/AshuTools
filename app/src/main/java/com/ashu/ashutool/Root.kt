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
import android.os.SystemClock
import com.topjohnwu.superuser.Shell
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale

/**
 * Every root command in the app goes through here.
 * Rules the rest of the code follows:
 *  - package names pass Safety.validPkg before they reach a command
 *  - governors and frequencies are only taken from lists read from the kernel
 *  - sysfs paths come from fixed whitelists, never from user input
 *  - nothing is ever remounted or written under /system
 */
object Root {
    init {
        Shell.setDefaultBuilder(Shell.Builder.create().setTimeout(15))
    }

    private val log = ArrayDeque<String>()

    fun isGranted(): Boolean = try { Shell.getShell().isRoot } catch (e: Exception) { false }

    /** Read-only commands. Not written to the action log. */
    fun run(vararg cmd: String): List<String> =
        try { Shell.cmd(*cmd).exec().out } catch (e: Exception) { emptyList() }

    /** State-changing commands. Logged so the user can see what the app did. */
    fun ok(vararg cmd: String): Boolean {
        note(cmd)
        return try { Shell.cmd(*cmd).exec().isSuccess } catch (e: Exception) { false }
    }

    /** State-changing command that also returns what it printed (errors included). Logged like [ok]. */
    fun out(cmd: String): List<String> {
        note(arrayOf(cmd))
        return try { Shell.cmd("$cmd 2>&1").exec().out } catch (e: Exception) { emptyList() }
    }

    @Synchronized
    private fun note(cmd: Array<out String>) {
        val t = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        log.addFirst("$t  ${cmd.joinToString("; ").take(150)}")
        while (log.size > 60) log.removeLast()
    }

    @Synchronized
    fun recent(): List<String> = log.toList()

    /** Single-quote a value so the shell cannot interpret it. */
    fun q(s: String) = "'" + s.replace("'", "'\\''") + "'"

    fun a11yId(ctx: Context) = "${ctx.packageName}/${ctx.packageName}.AshuAccessibility"

    /** Turn the instant-lock accessibility service on or off without touching other services. */
    @Volatile private var wrote = 0L

    fun setA11y(ctx: Context, on: Boolean): Boolean {
        wrote = SystemClock.elapsedRealtime()
        val me = a11yId(ctx)
        val cur = run("settings get secure enabled_accessibility_services").firstOrNull()?.trim().orEmpty()
        val list = if (cur.isBlank() || cur == "null") emptyList() else cur.split(":").filter { it.isNotBlank() }
        if (on && me in list) return ok("settings put secure accessibility_enabled 1")
        val next = if (on) list + me else list - me
        return if (next.isEmpty()) ok("settings delete secure enabled_accessibility_services")
        else ok(
            "settings put secure enabled_accessibility_services ${q(next.joinToString(":"))}",
            "settings put secure accessibility_enabled 1"
        )
    }

    /** True when the accessibility service is in the list of enabled services of the system. */
    fun a11yListed(ctx: Context): Boolean {
        val cur = run("settings get secure enabled_accessibility_services").firstOrNull()?.trim().orEmpty()
        return cur.split(":").any { it == a11yId(ctx) }
    }

    /**
     * Whether Ashutool should keep its accessibility service on by itself. The switch is "use_a11y". It also needs a reason:
     * the island, an app lock, a time limit, the reels blocker or a vault shortcut. With none of these there is nothing
     * for the service to do, and it is left off.
     */
    fun a11yWanted(ctx: Context): Boolean {
        if (!LockStore.bool(ctx, "use_a11y", true)) return false
        return LockStore.bool(ctx, "isl_on", false) || LockStore.locked(ctx).isNotEmpty() || Limits.all(ctx).isNotEmpty() ||
            LockStore.bool(ctx, "reel_ig", false) || LockStore.bool(ctx, "reel_yt", false) || LockStore.bool(ctx, "vault_vol", false) ||
            (LockStore.bool(ctx, "vault_dial", true) && LockStore.str(ctx, "vault_code", "").length in 4..6)
    }

    /**
     * Switches the accessibility service on and makes sure the system really started it. A service that is in the list
     * but never started (it crashed once, or the list was written at a bad moment) is taken out and put back. Blocks,
     * call it off the main thread. Does nothing while a payment app is in front, see [PaymentShield], and nothing when
     * the user has switched the automatic start off.
     */
    fun ensureA11y(ctx: Context): Boolean {
        if (!a11yWanted(ctx) || PaymentShield.engaged) return false
        if (AshuAccessibility.connected) return true
        // Android 13 and newer block the accessibility service of an app that was not installed from a store
        ok("appops set ${ctx.packageName} ACCESS_RESTRICTED_SETTINGS allow")
        setA11y(ctx, true)
        Thread.sleep(1500)
        if (AshuAccessibility.connected) return true
        setA11y(ctx, false)
        Thread.sleep(400)
        setA11y(ctx, true)
        Thread.sleep(1500)
        return AshuAccessibility.connected
    }

    /**
     * The service is not running but it should be. If it was running a moment ago and is now gone from the system list,
     * the user turned it off in Settings. That is respected: the automatic start is switched off, so it stays off.
     * Otherwise (the phone dropped it, or it was removed with the app) it is started again. Blocks.
     */
    fun reviveA11y(ctx: Context) {
        if (!a11yWanted(ctx) || PaymentShield.engaged) return
        // A change Ashutool made itself a moment ago (for a payment app, for example) is not the user switching it off
        if (AshuAccessibility.wasConnected && SystemClock.elapsedRealtime() - wrote > 20_000L && !a11yListed(ctx)) {
            LockStore.setBool(ctx, "use_a11y", false)
            Watchdog.syncFlags(ctx)
            return
        }
        ensureA11y(ctx)
    }

    /** Turns the automatic start off and the service off, for the "turn accessibility off" button. Blocks. */
    fun a11yOff(ctx: Context) {
        LockStore.setBool(ctx, "use_a11y", false)
        Watchdog.syncFlags(ctx)
        setA11y(ctx, false)
    }

    /** Grants the app what it needs, so the user never opens Settings. */
    fun bootstrap(ctx: Context) {
        val pkg = ctx.packageName
        ok(
            "appops set $pkg GET_USAGE_STATS allow",
            "appops set $pkg SYSTEM_ALERT_WINDOW allow",
            "pm grant $pkg android.permission.POST_NOTIFICATIONS",
            "pm grant $pkg android.permission.READ_PHONE_STATE",
            "pm grant $pkg android.permission.ANSWER_PHONE_CALLS",
            "dumpsys deviceidle whitelist +$pkg",
            // lets the call banner read the caller's name from the dialer's notification
            "cmd notification allow_listener $pkg/$pkg.CallNameService",
            // lets the Sound tile switch to silent without asking
            "cmd notification allow_dnd $pkg"
        )
        // Lets the monitor keep running in the background, so closing the app does not stop it
        ok(
            "cmd appops set $pkg RUN_IN_BACKGROUND allow",
            "cmd appops set $pkg RUN_ANY_IN_BACKGROUND allow",
            "am set-standby-bucket $pkg active"
        )
        if (a11yWanted(ctx)) ensureA11y(ctx)
        Watchdog.ensure(ctx)
    }
}
