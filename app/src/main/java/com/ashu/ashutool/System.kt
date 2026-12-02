/*
 * Ashutool - root toolkit for custom ROMs
 * Copyright (C) 2026 Ashutosh Nishad
 * Telegram: @ashutosh_07x (https://t.me/ashutosh_07x)
 *
 * Free software under the GNU GPL v3.0 or later, with the attribution terms in NOTICE.
 * Keep this header and the author credit in every copy and modified version.
 */

package com.ashu.ashutool

import android.app.ActivityManager
import android.content.Context
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.StyleSpan
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Rect
import android.media.AudioManager
import android.os.Build
import android.os.StatFs
import android.os.SystemClock
import android.telecom.TelecomManager
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

data class Policy(
    val id: Int, val cpus: String, val freqs: List<Int>,
    val maxF: Int, val minF: Int, val gov: String, val govs: List<String>
)

data class Mem(
    val total: Long, val avail: Long, val cached: Long, val buffers: Long,
    val swapTotal: Long, val swapFree: Long, val swappiness: Int
)

private val appUser = Regex("^u\\d+_a\\d+$")

data class Proc(val pid: Int, val user: String, val rssMb: Int, val name: String) {
    /** Only normal app processes can be killed from the UI. System and root processes are read-only. */
    val killable: Boolean get() = appUser.matches(user)
}

class Ticks(val total: Long, val ticks: Map<Int, Long>, val names: Map<Int, String>)
data class Vol(val label: String, val path: String, val total: Long, val free: Long)
data class DisplayInfo(
    val phys: Int, val cur: Int, val size: String,
    val anim: Float, val touches: Boolean, val awake: Boolean
)

/** Kernel and shell access, kept out of the UI code. Values written here are validated first. */
object Sys {
    private const val POL = "/sys/devices/system/cpu/cpufreq"
    private val govRe = Regex("^[A-Za-z0-9_\\-]+$")

    // ---- CPU clusters
    fun policies(): List<Policy> {
        val lines = Root.run(
            "grep -H . $POL/policy[0-9]*/related_cpus $POL/policy[0-9]*/scaling_available_frequencies " +
                "$POL/policy[0-9]*/scaling_available_governors $POL/policy[0-9]*/scaling_max_freq " +
                "$POL/policy[0-9]*/scaling_min_freq $POL/policy[0-9]*/scaling_governor"
        )
        val kv = HashMap<String, String>()
        for (l in lines) {
            val i = l.indexOf(':')
            if (i > 0) kv[l.substring(0, i).removePrefix("$POL/")] = l.substring(i + 1).trim()
        }
        val ids = kv.keys.mapNotNull { Regex("policy(\\d+)/").find(it)?.groupValues?.get(1)?.toIntOrNull() }
            .distinct().sorted()
        return ids.map { id ->
            fun g(f: String) = kv["policy$id/$f"] ?: ""
            Policy(
                id,
                g("related_cpus").trim().replace(" ", ","),
                g("scaling_available_frequencies").split(" ").mapNotNull { it.toIntOrNull() }.sorted(),
                g("scaling_max_freq").toIntOrNull() ?: 0,
                g("scaling_min_freq").toIntOrNull() ?: 0,
                g("scaling_governor"),
                g("scaling_available_governors").split(" ").filter { it.isNotBlank() }
            )
        }
    }

    fun setGov(p: Policy, g: String): Boolean =
        g in p.govs && govRe.matches(g) && Root.ok("echo $g > $POL/policy${p.id}/scaling_governor")

    /** Widens the range first so the kernel never sees min above max. */
    fun setRange(p: Policy, mn: Int, mx: Int): Boolean {
        if (mn <= 0 || mx <= 0 || mn > mx || p.freqs.isEmpty()) return false
        val top = p.freqs.last()
        return Root.ok(
            "echo $top > $POL/policy${p.id}/scaling_max_freq",
            "echo $mn > $POL/policy${p.id}/scaling_min_freq",
            "echo $mx > $POL/policy${p.id}/scaling_max_freq"
        )
    }

    fun setMax(p: Policy, f: Int): Boolean = f in p.freqs && setRange(p, minOf(p.minF.coerceAtLeast(1), f), f)
    fun setMin(p: Policy, f: Int): Boolean = f in p.freqs && setRange(p, f, maxOf(p.maxF, f))

    fun saveOriginal(ctx: Context, pols: List<Policy>) {
        if (pols.isEmpty() || LockStore.str(ctx, "cpu_orig", "").isNotEmpty()) return
        LockStore.setStr(ctx, "cpu_orig", pols.joinToString(";") { "${it.id}:${it.gov}:${it.minF}:${it.maxF}" })
    }

    fun restoreOriginal(ctx: Context): Boolean {
        val saved = LockStore.str(ctx, "cpu_orig", "")
        if (saved.isEmpty()) return false
        val pols = policies().associateBy { it.id }
        var ok = true
        for (e in saved.split(";")) {
            val p = e.split(":")
            if (p.size != 4) continue
            val pol = pols[p[0].toIntOrNull() ?: continue] ?: continue
            val mn = p[2].toIntOrNull() ?: continue
            val mx = p[3].toIntOrNull() ?: continue
            ok = setGov(pol, p[1]) && setRange(pol, mn, mx) && ok
        }
        return ok
    }

    // ---- Memory
    fun mem(): Mem {
        val kv = HashMap<String, Long>()
        var swappiness = 60
        for (l in Root.run("cat /proc/meminfo", "cat /proc/sys/vm/swappiness")) {
            val i = l.indexOf(':')
            if (i > 0) kv[l.substring(0, i)] = l.substring(i + 1).trim().split(" ")[0].toLongOrNull() ?: 0L
            else l.trim().toIntOrNull()?.let { swappiness = it }
        }
        return Mem(
            kv["MemTotal"] ?: 0, kv["MemAvailable"] ?: 0, kv["Cached"] ?: 0, kv["Buffers"] ?: 0,
            kv["SwapTotal"] ?: 0, kv["SwapFree"] ?: 0, swappiness
        )
    }

    fun setSwappiness(v: Int): Boolean = Root.ok("echo ${v.coerceIn(0, 100)} > /proc/sys/vm/swappiness")

    fun swaps(): List<String> = Root.run("cat /proc/swaps").drop(1).mapNotNull {
        it.trim().split(Regex("\\s+")).firstOrNull()?.takeIf { d -> d.startsWith("/dev/") && !d.contains(' ') }
    }

    fun swapOff(devs: List<String>): Boolean =
        devs.isNotEmpty() && Root.ok(*devs.filter { it.startsWith("/dev/") }.map { "swapoff ${Root.q(it)}" }.toTypedArray())

    fun swapOn(devs: List<String>): Boolean =
        devs.isNotEmpty() && Root.ok(*devs.filter { it.startsWith("/dev/") }.map { "swapon ${Root.q(it)}" }.toTypedArray())

    fun availMb(ctx: Context): Long {
        val mi = ActivityManager.MemoryInfo()
        ctx.getSystemService(ActivityManager::class.java).getMemoryInfo(mi)
        return mi.availMem / 1048576
    }

    /** Force-stops third-party apps. Launchers, keyboards, dialer and root managers are never touched. */
    fun killBackground(ctx: Context, except: String? = null): Int {
        val keep = setOfNotNull(except, Fg.pkg, ctx.packageName)
        val pkgs = Root.run("pm list packages -3")
            .map { it.trim().removePrefix("package:") }
            .filter { Safety.validPkg(it) && it !in keep && !Safety.isProtected(ctx, it) }
        if (pkgs.isNotEmpty()) Root.ok(*pkgs.map { "am force-stop $it" }.toTypedArray())
        return pkgs.size
    }

    fun dropCaches(): Boolean = Root.ok("sync", "echo 3 > /proc/sys/vm/drop_caches")

    fun boost(ctx: Context, except: String? = null): Int {
        val n = killBackground(ctx, except)
        Root.ok("pm trim-caches 999999999999")
        dropCaches()
        return n
    }

    // ---- Processes
    fun procs(limit: Int = 40): List<Proc> = Root.run("ps -A -o PID,USER,RSS,NAME").drop(1).mapNotNull { l ->
        val p = l.trim().split(Regex("\\s+"), 4)
        if (p.size < 4) return@mapNotNull null
        val pid = p[0].toIntOrNull() ?: return@mapNotNull null
        val mb = ((p[2].toLongOrNull() ?: 0L) / 1024).toInt()
        if (mb <= 0) null else Proc(pid, p[1], mb, p[3].substringAfterLast('/'))
    }.sortedByDescending { it.rssMb }.take(limit)

    /** Downloaded apps that are running now. Preinstalled and protected apps are never listed. */
    fun runningApps(ctx: Context): List<Triple<String, String, Int>> {
        val pm = ctx.packageManager
        val by = LinkedHashMap<String, Int>()
        for (p in procs(300)) if (p.killable) {
            val pkg = p.name.substringBefore(':')
            if (Safety.validPkg(pkg)) by[pkg] = (by[pkg] ?: 0) + p.rssMb
        }
        return by.entries.mapNotNull { (pkg, mb) ->
            try {
                val ai = pm.getApplicationInfo(pkg, 0)
                if ((ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0 || Safety.isProtected(ctx, pkg, ai.uid)) null
                else Triple(pkg, pm.getApplicationLabel(ai).toString(), mb)
            } catch (e: Exception) { null }
        }.sortedByDescending { it.third }
    }

    fun kill(p: Proc): Boolean = p.killable && p.pid > 1000 && Root.ok("kill -9 ${p.pid}")

    /** CPU ticks per process, from /proc. Two samples give a per-process CPU share. */
    fun procTicks(): Ticks {
        val lines = Root.run("head -n 1 /proc/stat", "cat /proc/[0-9]*/stat", "ps -A -o PID,NAME")
        var total = 0L
        val ticks = HashMap<Int, Long>()
        val names = HashMap<Int, String>()
        val statRe = Regex("^(\\d+) \\(")
        for (l in lines) {
            if (l.startsWith("cpu ")) {
                total = l.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }.take(8).sum()
                continue
            }
            val m = statRe.find(l)
            if (m != null) {
                val pid = m.groupValues[1].toIntOrNull() ?: continue
                val close = l.lastIndexOf(')')
                if (close < 0 || close + 2 > l.length) continue
                val rest = l.substring(close + 2).split(' ')
                val u = rest.getOrNull(11)?.toLongOrNull() ?: continue
                val s = rest.getOrNull(12)?.toLongOrNull() ?: continue
                ticks[pid] = u + s
                continue
            }
            val t = l.trim()
            val sp = t.indexOf(' ')
            if (sp > 0) t.substring(0, sp).toIntOrNull()?.let { names[it] = t.substring(sp + 1).trim() }
        }
        return Ticks(total, ticks, names)
    }

    /** Estimated battery use per app since the last full charge, from the system's own stats. */
    fun appPower(ctx: Context): List<Triple<String, String, Float>> {
        val pm = ctx.packageManager
        val re = Regex("^\\s*Uid (\\S+): ([0-9.]+)")
        val ure = Regex("^u(\\d+)a(\\d+)$")
        val byPkg = LinkedHashMap<String, Float>()
        var inSection = false
        for (l in Root.run("dumpsys batterystats --charged")) {
            if (l.contains("Estimated power use (mAh)")) { inSection = true; continue }
            if (!inSection) continue
            if (l.isBlank()) { if (byPkg.isNotEmpty()) break else continue }
            val m = re.find(l) ?: continue
            val name = m.groupValues[1]
            val mah = m.groupValues[2].toFloatOrNull() ?: continue
            val uid = ure.find(name)?.let { it.groupValues[1].toInt() * 100000 + 10000 + it.groupValues[2].toInt() }
                ?: name.toIntOrNull() ?: continue
            val pkg = pm.getPackagesForUid(uid)?.firstOrNull() ?: continue
            byPkg[pkg] = (byPkg[pkg] ?: 0f) + mah
        }
        return byPkg.entries.sortedByDescending { it.value }.take(20).map { (pkg, mah) ->
            val label = try { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() } catch (e: Exception) { pkg }
            Triple(pkg, label, mah)
        }
    }

    // ---- Storage
    fun volumes(): List<Vol> = listOf(
        "Data" to "/data", "System" to "/system", "Vendor" to "/vendor",
        "Product" to "/product", "Cache" to "/cache"
    ).mapNotNull { (label, path) ->
        try {
            val s = StatFs(path)
            if (s.totalBytes > 0) Vol(label, path, s.totalBytes, s.availableBytes) else null
        } catch (e: Exception) {
            null
        }
    }

    // ---- Display
    fun display(): DisplayInfo {
        val lines = Root.run(
            "wm density", "wm size",
            "settings get global window_animation_scale",
            "settings get system show_touches",
            "settings get global stay_on_while_plugged_in"
        )
        fun num(prefix: String) = lines.firstOrNull { it.startsWith(prefix) }
            ?.substringAfter(':')?.trim()?.toIntOrNull()
        val phys = num("Physical density") ?: 0
        val cur = num("Override density") ?: phys
        val size = (lines.firstOrNull { it.startsWith("Override size") } ?: lines.firstOrNull { it.startsWith("Physical size") })
            ?.substringAfter(':')?.trim() ?: "-"
        val plain = lines.filter { !it.contains(':') }.map { it.trim() }
        return DisplayInfo(
            phys, cur, size,
            plain.getOrNull(0)?.toFloatOrNull() ?: 1f,
            plain.getOrNull(1) == "1",
            (plain.getOrNull(2)?.toIntOrNull() ?: 0) != 0
        )
    }

    fun setDensity(dpi: Int): Boolean = dpi in 120..800 && Root.ok("wm density $dpi")
    fun resetDensity(): Boolean = Root.ok("wm density reset")

    fun setAnim(v: Float): Boolean {
        val x = v.coerceIn(0f, 5f)
        return Root.ok(
            "settings put global window_animation_scale $x",
            "settings put global transition_animation_scale $x",
            "settings put global animator_duration_scale $x"
        )
    }

    // ---- Device
    fun device(): List<Pair<String, String>> {
        val props = listOf(
            "Model" to "ro.product.model", "Brand" to "ro.product.brand", "Device" to "ro.product.device",
            "Android" to "ro.build.version.release", "SDK level" to "ro.build.version.sdk",
            "ROM build" to "ro.build.display.id", "Security patch" to "ro.build.version.security_patch",
            "Platform" to "ro.board.platform", "ABI" to "ro.product.cpu.abi", "Fingerprint" to "ro.build.fingerprint"
        )
        val cmds = props.map { (l, p) -> "echo \"$l|\$(getprop $p)\"" } + listOf(
            "echo \"Kernel|\$(uname -r)\"",
            "echo \"SELinux|\$(getenforce)\"",
            "echo \"Uptime|\$(cut -d. -f1 /proc/uptime)\""
        )
        return Root.run(*cmds.toTypedArray()).mapNotNull { l ->
            val i = l.indexOf('|')
            if (i > 0) l.substring(0, i) to l.substring(i + 1).trim() else null
        }
    }

    fun fmtUptime(sec: Long): String {
        val d = sec / 86400
        val h = sec % 86400 / 3600
        val m = sec % 3600 / 60
        return if (d > 0) "${d}d ${h}h ${m}m" else "${h}h ${m}m"
    }
}

// ===================================================================== Charging

/**
 * Charging control through well-known sysfs nodes. Only the fixed paths below are ever written,
 * and charging is always switched back on when unplugged, on service stop and after a crash.
 */
object Charge {
    class Caps(val toggle: Triple<String, String, String>?, val current: String?, val limit: String?)

    private const val B = "/sys/class/power_supply/battery"
    private val toggles = listOf(
        Triple("$B/charging_enabled", "1", "0"),
        Triple("$B/battery_charging_enabled", "1", "0"),
        Triple("$B/mmi_charging_enable", "1", "0"),
        Triple("$B/input_suspend", "0", "1"),
        Triple("/sys/class/qcom-battery/input_suspend", "0", "1"),
        Triple("$B/batt_slate_mode", "0", "1"),
        Triple("/sys/devices/platform/google,charger/charge_disable", "0", "1"),
        Triple("/sys/devices/platform/soc/soc:oplus_chg_core/oplus_chg/battery/mmi_charging_enable", "1", "0")
    )
    private val currents = listOf("$B/constant_charge_current_max", "$B/constant_charge_current")
    private val limits = listOf("$B/charge_control_end_threshold", "/sys/devices/platform/google,charger/charge_stop_level")

    @Volatile var caps: Caps? = null
    @Volatile var off = false
    @Volatile private var lastHw = -1

    fun detect(): Caps {
        val all = (toggles.map { it.first } + currents + limits).distinct()
        val found = Root.run("for f in ${all.joinToString(" ")}; do [ -e \"\$f\" ] && echo \"\$f\"; done")
            .map { it.trim() }.toSet()
        val c = Caps(toggles.firstOrNull { it.first in found }, currents.firstOrNull { it in found }, limits.firstOrNull { it in found })
        caps = c
        return c
    }

    fun setCharging(on: Boolean): Boolean {
        val t = (caps ?: detect()).toggle ?: return false
        return Root.ok("echo ${if (on) t.second else t.third} > ${t.first}")
    }

    fun isEnabled(): Boolean? {
        val t = (caps ?: detect()).toggle ?: return null
        val v = Root.run("cat ${t.first}").firstOrNull()?.trim() ?: return null
        return v == t.second
    }

    fun readCurrent(): Int? {
        val n = (caps ?: detect()).current ?: return null
        return Root.run("cat $n").firstOrNull()?.trim()?.toIntOrNull()
    }

    fun setCurrentUa(ctx: Context, ua: Int): Boolean {
        val n = (caps ?: detect()).current ?: return false
        if (LockStore.int(ctx, "cur_orig", -1) < 0) readCurrent()?.let { LockStore.setInt(ctx, "cur_orig", it) }
        return Root.ok("echo ${ua.coerceIn(300_000, 6_000_000)} > $n")
    }

    fun restoreCurrent(ctx: Context): Boolean {
        val n = (caps ?: detect()).current ?: return false
        val o = LockStore.int(ctx, "cur_orig", -1)
        return o > 0 && Root.ok("echo $o > $n")
    }

    /** Called when the service starts or stops. Never leave the phone unable to charge. */
    fun recover(ctx: Context) {
        if (LockStore.bool(ctx, "cl_off_state", false)) {
            if (setCharging(true)) LockStore.setBool(ctx, "cl_off_state", false)
            off = false
        }
    }

    fun enforce(ctx: Context, s: Snap) {
        val c = caps ?: detect()
        if (c.toggle == null && c.limit == null) return
        val plugged = s.batt.plugged != "Battery"
        val limitOn = LockStore.bool(ctx, "cl_on", false)
        val lim = LockStore.int(ctx, "cl_limit", 80).coerceIn(30, 100)
        val manual = LockStore.bool(ctx, "cl_manual", false)
        val tempOn = LockStore.bool(ctx, "cl_temp_on", false)
        val tmax = LockStore.int(ctx, "cl_temp", 42).coerceIn(30, 55)
        if (c.limit != null) {
            val want = if (limitOn) lim else 100
            if (lastHw != want && Root.ok("echo $want > ${c.limit}")) lastHw = want
        }
        if (c.toggle == null) return
        val soft = limitOn && c.limit == null
        val hit = soft && s.batt.level >= lim
        val resumeOk = !soft || s.batt.level <= lim - 3
        val hot = tempOn && s.batt.tempC >= tmax
        val coolOk = !tempOn || s.batt.tempC <= tmax - 3
        val shouldOff = plugged && (manual || (if (off) !(resumeOk && coolOk) else (hit || hot)))
        if (shouldOff && !off) {
            if (setCharging(false)) { off = true; LockStore.setBool(ctx, "cl_off_state", true) }
        } else if (!shouldOff && off) {
            if (setCharging(true)) { off = false; LockStore.setBool(ctx, "cl_off_state", false) }
        }
    }
}

// ===================================================================== Firewall

/** Per-app network blocking in its own iptables chain. Flushing that chain removes every rule. */
object Firewall {
    private const val CHAIN = "ashu_fw"

    private fun uidOf(ctx: Context, pkg: String): Int? =
        try { ctx.packageManager.getApplicationInfo(pkg, 0).uid } catch (e: Exception) { null }

    fun applyAll(ctx: Context): Boolean {
        val modes = LockStore.netModes(ctx)
        val cmds = ArrayList<String>()
        for (ipt in listOf("iptables", "ip6tables")) {
            cmds += "$ipt -N $CHAIN 2>/dev/null"
            cmds += "$ipt -F $CHAIN"
            cmds += "$ipt -C OUTPUT -j $CHAIN 2>/dev/null || $ipt -I OUTPUT 1 -j $CHAIN"
            for ((pkg, mode) in modes) {
                if (!Safety.validPkg(pkg) || Safety.isProtected(ctx, pkg)) continue
                val uid = uidOf(ctx, pkg) ?: continue
                if (uid < 10000) continue
                val own = "-m owner --uid-owner $uid"
                when (mode) {
                    1 -> cmds += "$ipt -A $CHAIN $own ! -o wlan+ ! -o lo -j REJECT"
                    2 -> cmds += "$ipt -A $CHAIN $own -o wlan+ -j REJECT"
                    3 -> cmds += "$ipt -A $CHAIN $own ! -o lo -j REJECT"
                }
            }
        }
        return Root.ok(*cmds.toTypedArray())
    }

    fun clearAll(): Boolean = Root.ok("iptables -F $CHAIN", "ip6tables -F $CHAIN")
}

// ======================================================================== Games

object GameUi {
    /** 0 standard, 1 performance, 2 battery saver. */
    var profile by mutableIntStateOf(0)
    var perf by mutableStateOf(false)
    /** True while heads-up popups are blocked. */
    var heads by mutableStateOf(false)
    var dnd by mutableStateOf(false)
    var rec by mutableStateOf(false)
}

/**
 * Game mode. Everything it changes is saved first and restored when the game closes,
 * and again on the next service start if the app was killed in between.
 */
object GameMode {
    @Volatile var active: String? = null
    @Volatile var cached: Set<String> = emptySet()

    /** Popular games that are often installed outside the Play Store, where Android has no game category for them. */
    private val KNOWN_GAMES = setOf(
        "com.tencent.ig", "com.pubg.imobile", "com.pubg.krmobile", "com.vng.pubgmobile", "com.rekoo.pubgm",
        "com.dts.freefireth", "com.dts.freefiremax", "com.activision.callofduty.shooter", "com.garena.game.codm",
        "com.mobile.legends", "com.miHoYo.GenshinImpact", "com.HoYoverse.hkrpgoversea", "com.roblox.client",
        "com.mojang.minecraftpe", "com.kiloo.subwaysurf", "com.imangi.templerun2", "com.epicgames.fortnite",
        "com.levelinfinite.sgameGlobal", "com.proximabeta.mf.uamo", "com.axlebolt.standoff2", "com.innersloth.spacemafia",
        "com.nianticlabs.pokemongo", "com.ea.gp.apexlegendsmobilefps", "com.tencent.tmgp.cod"
    )

    /** SCREEN_ORIENTATION_LANDSCAPE, REVERSE_LANDSCAPE, SENSOR_LANDSCAPE and USER_LANDSCAPE. */
    private val LANDSCAPE_MODES = setOf(0, 8, 6, 11)

    private val GAME_PREFIXES = listOf(
        "com.supercell.", "com.gameloft.", "com.miHoYo.", "com.HoYoverse.", "com.activision.", "com.garena.game.",
        "com.ea.game.", "com.ea.gp.", "com.king.", "com.zynga.", "com.rovio.", "com.tencent.tmgp.", "com.pubg."
    )

    /** Everything Ashutool treats as a game: Android's own game flag and category, known titles, and what you added by hand. */
    @Suppress("DEPRECATION")
    fun games(ctx: Context): Set<String> {
        val pm = ctx.packageManager
        val auto = try {
            pm.getInstalledApplications(0)
                .filter { a ->
                    (a.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && (
                        a.category == ApplicationInfo.CATEGORY_GAME ||
                            (a.flags and ApplicationInfo.FLAG_IS_GAME) != 0 ||
                            a.packageName in KNOWN_GAMES ||
                            GAME_PREFIXES.any { a.packageName.startsWith(it) }
                        )
                }
                .map { it.packageName }.toSet()
        } catch (e: Exception) { emptySet() }
        // Sideloaded games often carry no category. A launcher screen that is locked to landscape and has no
        // category is almost always a game, so those count too. Anything wrong can be removed by hand.
        val landscape = try {
            val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(main, 0)
                .filter { it.activityInfo.screenOrientation in LANDSCAPE_MODES }
                .map { it.activityInfo.packageName }.toSet()
        } catch (e: Exception) { emptySet<String>() }
        val guessed = try {
            pm.getInstalledApplications(0)
                .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && it.category == ApplicationInfo.CATEGORY_UNDEFINED && it.packageName in landscape }
                .map { it.packageName }.toSet()
        } catch (e: Exception) { emptySet<String>() }
        val set = (auto + guessed + LockStore.set(ctx, "g_added") - LockStore.set(ctx, "g_removed"))
            .filter { it != ctx.packageName && Safety.validPkg(it) }.toSet()
        cached = set
        return set
    }

    fun setGame(ctx: Context, pkg: String, on: Boolean) {
        val added = LockStore.set(ctx, "g_added").toMutableSet()
        val removed = LockStore.set(ctx, "g_removed").toMutableSet()
        if (on) { added += pkg; removed -= pkg } else { removed += pkg; added -= pkg }
        LockStore.setSet(ctx, "g_added", added)
        LockStore.setSet(ctx, "g_removed", removed)
        games(ctx)
    }

    fun setPerf(ctx: Context, on: Boolean): Boolean = setProfile(ctx, if (on) 1 else 0)

    /**
     * Standard puts the governors back the way they were. Performance uses the performance governor.
     * Battery saver uses the most saving governor the phone has. What was there before is remembered and restored.
     */
    fun setProfile(ctx: Context, profile: Int): Boolean {
        val pols = Sys.policies()
        if (pols.isEmpty()) return false
        if (profile != 0) {
            if (LockStore.str(ctx, "g_prev_gov", "").isEmpty()) {
                LockStore.setStr(ctx, "g_prev_gov", pols.joinToString(",") { "${it.id}:${it.gov}" })
            }
            pols.forEach { p ->
                val g = if (profile == 1) {
                    val want = LockStore.str(ctx, "g_gov", "performance")
                    if (want in p.govs) want else if ("performance" in p.govs) "performance" else p.gov
                } else {
                    listOf("powersave", "conservative", "ondemand").firstOrNull { it in p.govs } ?: p.gov
                }
                Sys.setGov(p, g)
            }
            GameUi.profile = profile
            GameUi.perf = profile == 1
        } else {
            val byId = pols.associateBy { it.id }
            LockStore.str(ctx, "g_prev_gov", "").split(",").forEach { e ->
                val x = e.split(":")
                if (x.size == 2) byId[x[0].toIntOrNull()]?.let { Sys.setGov(it, x[1]) }
            }
            LockStore.setStr(ctx, "g_prev_gov", "")
            GameUi.profile = 0
            GameUi.perf = false
        }
        return true
    }

    fun setDnd(ctx: Context, on: Boolean): Boolean {
        if (on) {
            if (LockStore.str(ctx, "g_prev_zen", "").isEmpty()) {
                LockStore.setStr(ctx, "g_prev_zen", Root.run("settings get global zen_mode").firstOrNull()?.trim() ?: "0")
            }
            GameUi.dnd = Root.ok("cmd notification set_dnd priority")
        } else {
            val z = LockStore.str(ctx, "g_prev_zen", "0")
            if (z == "0" || z == "null") Root.ok("cmd notification set_dnd off")
            LockStore.setStr(ctx, "g_prev_zen", "")
            GameUi.dnd = false
        }
        return true
    }

    fun start(ctx: Context, pkg: String) {
        active = pkg
        if (LockStore.bool(ctx, "g_kill", false)) Sys.killBackground(ctx, pkg)
        val auto = LockStore.int(ctx, "g_profile_auto", 0)
        if (auto != 0) setProfile(ctx, auto)
        if (LockStore.bool(ctx, "g_dnd", false)) setDnd(ctx, true)
        if (LockStore.bool(ctx, "g_headsup", false)) setHeadsUp(ctx, true)
    }

    /** Blocks or allows heads-up popups. What you had before is remembered and put back. */
    fun setHeadsUp(ctx: Context, block: Boolean): Boolean {
        if (block) {
            if (LockStore.str(ctx, "g_prev_heads", "").isEmpty()) {
                val cur = Root.run("settings get global heads_up_notifications_enabled").firstOrNull()?.trim()
                LockStore.setStr(ctx, "g_prev_heads", if (cur == "0") "0" else "1")
            }
            GameUi.heads = Root.ok("settings put global heads_up_notifications_enabled 0")
        } else {
            val prev = LockStore.str(ctx, "g_prev_heads", "")
            if (prev.isNotEmpty()) {
                Root.ok("settings put global heads_up_notifications_enabled ${if (prev == "0") "0" else "1"}")
                LockStore.setStr(ctx, "g_prev_heads", "")
            }
            GameUi.heads = false
        }
        return true
    }

    fun stop(ctx: Context) {
        if (LockStore.str(ctx, "g_prev_gov", "").isNotEmpty()) setPerf(ctx, false)
        if (LockStore.str(ctx, "g_prev_zen", "").isNotEmpty()) setDnd(ctx, false)
        if (LockStore.str(ctx, "g_prev_heads", "").isNotEmpty()) setHeadsUp(ctx, false)
        active = null
    }

    /** If the app was killed while a game was running, put the phone back to how it was. */
    fun recover(ctx: Context) {
        if (active == null && (LockStore.str(ctx, "g_prev_gov", "").isNotEmpty() || LockStore.str(ctx, "g_prev_zen", "").isNotEmpty() ||
                LockStore.str(ctx, "g_prev_heads", "").isNotEmpty())) {
            stop(ctx)
        }
    }
}

// ================================================================= Notification

private fun hoursText(h: Float): String {
    val m = (h * 60f).toInt().coerceIn(0, 99 * 60)
    return "${m / 60}h ${m % 60}m"
}

/**
 * Extra battery lines for the notification, all worked out from numbers Ashutool already keeps:
 *  - Idle drain: the average current while the screen was off since the last unplug, and what that is per hour
 *  - Screen time: screen on and screen off since the last unplug, and the charge used
 *  - Active drain: the average current while the screen was on
 *  - Time left, or time to full, at the current rate
 */
private fun batteryExtras(ctx: Context, s: Snap): List<String> {
    val out = ArrayList<String>()
    val b = s.batt
    val sv = try { Session.view(ctx) } catch (e: Exception) { null }
    val cap = if (b.estMah > 0) b.estMah else b.designMah
    if (sv != null && !sv.charging) {
        val offH = sv.offMs / 3_600_000f
        val onH = sv.onMs / 3_600_000f
        if (LockStore.bool(ctx, "n_idle", true)) {
            val deep = if (sv.offMs > 0L) (sv.deepMs * 100f / sv.offMs).toInt() else 0
            out += if (sv.hasMah && offH >= 0.03f) {
                val ma = sv.offMah / offH
                "Idle drain ${ma.toInt()} mA" + (if (cap > 0) " (${"%.1f".format(ma / cap * 100f)}%/h)" else "") + "   deep sleep $deep%"
            } else if (sv.offMs > 0L) "Idle drain measuring   deep sleep $deep%"
            else "Idle drain is measured while the screen is off"
        }
        if (LockStore.bool(ctx, "n_screen", true)) {
            val used = if (sv.hasMah) "   used ${sv.mah.toInt()} mAh" else ""
            out += "Screen on ${fmtDuration(sv.onMs)}   off ${fmtDuration(sv.offMs)}$used"
        }
        if (LockStore.bool(ctx, "n_active", false) && sv.hasMah && onH >= 0.03f) {
            out += "Active drain ${(sv.onMah / onH).toInt()} mA while the screen is on"
        }
    }
    if (LockStore.bool(ctx, "n_remain", true)) {
        val r = s.ratePh
        if (r != null && Math.abs(r) > 0.05f) {
            out += if (r < 0f) "About ${hoursText(b.level / -r)} left at this rate"
            else if (b.level < 100) "About ${hoursText((100 - b.level) / r)} to full" else "Fully charged"
        }
    }
    return out
}

/** The time as hours, minutes and seconds, like "1h 53m 45s". */
private fun hms(ms: Long): String {
    val t = (ms / 1000L).coerceAtLeast(0L)
    return "${t / 3600}h ${(t % 3600) / 60}m ${t % 60}s"
}

private fun pct1(part: Long, whole: Long): String = if (whole <= 0L) "0.0%" else "${"%.1f".format(part * 100.0 / whole)}%"

/**
 * One line of the notification. [rank] says how important it is: when there is no room the lines with the highest number go
 * first. [text] is the line in Standard and Minimal style, [detail] the same line explained, for Detailed style.
 * A line with an empty [text] exists only in Detailed style.
 */
private class NRow(val rank: Int, val text: String, val detail: String = text)

/** The small line next to the app name at the top of the notification, like "Discharging . 27% . 3.2 W". */
fun statsHeader(ctx: Context, s: Snap): String {
    val b = s.batt
    val state = if (b.status == "-" || b.status == "Unknown") (if (b.charging) "Charging" else "Discharging") else b.status
    val watt = if (LockStore.bool(ctx, "n_watt", true) && b.mv > 0) " \u2022 ${"%.1f".format(Math.abs(b.ma) * b.mv / 1_000_000f)} W" else ""
    return "$state \u2022 ${b.level}%$watt"
}

/** Makes the name before the colon of each line bold, so the notification reads like a small table. */
fun styledBody(body: String): CharSequence {
    val sb = SpannableStringBuilder()
    body.split('\n').forEachIndexed { i, line ->
        if (i > 0) sb.append('\n')
        val start = sb.length
        sb.append(line)
        val c = line.indexOf(':')
        if (c in 1..24) sb.setSpan(StyleSpan(Typeface.BOLD), start, start + c + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    return sb
}

/**
 * Title and body for the live notification.
 *
 * Title: the current, the temperature and the time left ("Now: 868mA . 38C . 1h 22m left"). The state ("Discharging"), the level
 * and the time since you unplugged are in the small header, see [statsHeader] and the service.
 *
 * Style (n_mode): 0 Standard, 1 Minimal, 2 Detailed.
 *  - Standard: the processor first, then free memory, frequency and governor, the drain now and over 24 hours, active and idle
 *    drain, screen on and screen off with the battery each used, deep sleep and awake. At most [n_lines] lines (8 by default,
 *    0 for all): when there are more, the least important go first, the frequency and governor first.
 *  - Minimal: only the processor, the drain and the screen on and off.
 *  - Detailed: every line, each one explained, and a few more (since unplug, voltage and capacity). No limit.
 * Used by the service and by the preview card. Network speed is not here: it lives in the status bar only.
 */
fun statsLines(ctx: Context, s: Snap): Pair<String, String> {
    if (Guard.safe) return "Ashutool safe mode" to "Auto features are paused. Open Settings to resume."
    if (!LockStore.bool(ctx, "n_on", true)) return "Ashutool is running" to "Tap to open"
    val b = s.batt
    val mode = LockStore.int(ctx, "n_mode", 0)
    val rate = s.ratePh
    val v = try { Session.view(ctx) } catch (e: Exception) { null }
    val cap = if (b.estMah > 0) b.estMah else b.designMah

    val title = if (!LockStore.bool(ctx, "n_batt", true)) "Ashutool is running" else {
        val t = ArrayList<String>()
        t += "Now: ${Math.abs(b.ma)}mA"
        t += "${"%.0f".format(b.tempC)}\u00B0C"
        if (LockStore.bool(ctx, "n_remain", true) && rate != null && Math.abs(rate) > 0.05f) {
            t += if (rate < 0f) "${hoursText(b.level / -rate)} left"
            else if (b.level < 100) "${hoursText((100 - b.level) / rate)} to full" else "Full"
        }
        t.joinToString(" \u2022 ")
    }

    val rows = ArrayList<NRow>()

    // 1. The processor comes first
    val cpuStd = ArrayList<String>()
    val cpuDet = ArrayList<String>()
    if (LockStore.bool(ctx, "n_cpu", true)) { cpuStd += "CPU: ${s.cpu.toInt()}%"; cpuDet += "CPU load: ${s.cpu.toInt()}%" }
    if (LockStore.bool(ctx, "n_temp", true)) { cpuStd += "${s.cpuTemp.toInt()}\u00B0C"; cpuDet += "CPU temp: ${s.cpuTemp.toInt()}\u00B0C" }
    if (LockStore.bool(ctx, "n_ram", true)) { cpuStd += "RAM ${s.ramPct.toInt()}%"; cpuDet += "RAM used: ${s.ramPct.toInt()}%" }
    if (cpuStd.isNotEmpty()) rows += NRow(1, cpuStd.joinToString(" \u2022 "), cpuDet.joinToString(" \u2022 "))
    if (LockStore.bool(ctx, "n_ram_free", true) && s.ramTotalMb > 0L) {
        val free = "${"%.1f".format((s.ramTotalMb - s.ramUsedMb).coerceAtLeast(0L) / 1024f)} GB out of ${"%.1f".format(s.ramTotalMb / 1024f)} GB"
        rows += NRow(2, "Free RAM: $free", "Free RAM: $free (the rest is in use)")
    }
    if (LockStore.bool(ctx, "n_freq", true)) {
        val mhz = (s.cores.maxOfOrNull { it.khz } ?: 0) / 1000
        val gov = if (s.gov != "-" && s.gov.isNotEmpty()) s.gov else ""
        rows += NRow(
            5, "Core max: $mhz MHz" + (if (gov.isNotEmpty()) " \u2022 $gov" else ""),
            "Fastest core: $mhz MHz" + (if (gov.isNotEmpty()) " \u2022 Governor: $gov (how the CPU picks its speed)" else "")
        )
    }

    // 2. Drain now and over 24 hours, then with the screen on and off
    if (LockStore.bool(ctx, "n_drain", true)) {
        if (b.charging) {
            if (rate != null && rate > 0.05f) {
                val r = "+${"%.1f".format(rate)}%/h"
                rows += NRow(1, "Charging: $r", "Charge rate: $r (battery filling)")
            }
        } else {
            val now = if (rate == null) "measuring" else "${"%.1f".format(Math.abs(rate))}%/h"
            val day = if (s.avg24 > 0f) "${"%.1f".format(s.avg24)}%/h" else "-"
            rows += NRow(1, "Drain: $now \u2022 24h: $day", "Drain now: $now \u2022 24 hour average: $day (${"%.0f".format(s.drain24)}% used in 24 h)")
            val sv = v
            if (sv != null && !sv.charging && (sv.onMs >= 180_000L || sv.offMs >= 180_000L)) {
                fun per(ms: Long, mahV: Float, drop: Int): String {
                    if (ms < 180_000L) return "measuring"
                    val used = if (sv.hasMah && cap > 0 && mahV >= 0f) mahV / cap * 100f else drop.toFloat()
                    return "${"%.1f".format(used / (ms / 3_600_000f))}%/h"
                }
                val a = per(sv.onMs, sv.onMah, sv.onDrop)
                val i = per(sv.offMs, sv.offMah, sv.offDrop)
                rows += NRow(3, "Active: $a \u2022 Idle: $i", "Active drain: $a with the screen on \u2022 Idle drain: $i with it off")
            }
        }
    }

    // 3. Screen on and off, with the share of the battery each one used, then deep sleep and awake
    val showScreen = LockStore.bool(ctx, "n_screen", true)
    val showDeep = LockStore.bool(ctx, "n_deep", true)
    if (v != null && v.totalMs > 0L && (showScreen || showDeep)) {
        fun used(mahV: Float, drop: Int): String =
            if (v.charging) ""
            else if (v.hasMah && cap > 0 && mahV >= 0f) " \u2022 ${"%.1f".format(mahV / cap * 100f)}% (${mahV.toInt()} mAh)"
            else " \u2022 $drop%"
        fun perHour(ms: Long, mahV: Float, drop: Int): String {
            if (v.charging || ms < 600_000L) return ""
            val p = if (v.hasMah && cap > 0 && mahV >= 0f) mahV / cap * 100f else drop.toFloat()
            return " \u2022 ${"%.1f".format(p / (ms / 3_600_000f))}%/h"
        }
        val on = hms(v.onMs) + used(v.onMah, v.onDrop)
        val off = hms(v.offMs) + used(v.offMah, v.offDrop)
        if (showScreen) {
            rows += NRow(1, "Screen On: $on", "Screen On (screen lit): $on${perHour(v.onMs, v.onMah, v.onDrop)}")
            rows += NRow(1, "Screen Off: $off", "Screen Off (screen dark): $off${perHour(v.offMs, v.offMah, v.offDrop)}")
        }
        val asleep = v.deepMs + v.awakeMs
        if (showDeep && asleep > 0L) {
            val deep = "${hms(v.deepMs)} \u2022 ${pct1(v.deepMs, asleep)}"
            val awake = "${hms(v.awakeMs)} \u2022 ${pct1(v.awakeMs, asleep)}"
            rows += NRow(2, "Deep sleep: $deep", "Deep sleep: $deep of the screen-off time (CPU fully asleep, best for the battery)")
            rows += NRow(2, "Awake: $awake", "Awake: $awake of the screen-off time (CPU kept running)")
        }
        if (showScreen && !v.charging) rows += NRow(6, "", "Since unplugged: ${hms(v.totalMs)} \u2022 ${v.startLevel}% to ${b.level}%")
    }
    if (b.mv > 0) {
        rows += NRow(
            6, "",
            "Battery: ${"%.2f".format(b.mv / 1000f)} V \u2022 ${"%.1f".format(Math.abs(b.ma) * b.mv / 1_000_000f)} W \u2022 health ${b.health}" +
                (if (cap > 0) " \u2022 about $cap mAh" else "")
        )
    }
    if (LockStore.bool(ctx, "n_storage", false)) rows += NRow(4, "Free storage: ${"%.1f".format(s.freeGb)} GB", "Free storage: ${"%.1f".format(s.freeGb)} GB on the data partition")

    // Which lines are shown. Detailed shows all and explains them, Minimal only the main ones, Standard fits the phone.
    val shown = ArrayList(rows)
    if (mode != 2) shown.removeAll { it.text.isEmpty() }
    if (mode == 1) shown.removeAll { it.rank > 1 }
    val limit = LockStore.int(ctx, "n_lines", 8)
    if (mode == 0 && limit > 0) {
        while (shown.size > limit) {
            val worst = shown.maxOf { it.rank }
            shown.removeAt(shown.indexOfLast { it.rank == worst })
        }
    }
    return title to shown.joinToString("\n") { if (mode == 2) it.detail else it.text }.ifEmpty { "Tap to open" }
}


// =================================================================== Recorder

/** Screen recording through screenrecord. Long recordings are saved in parts under three minutes. */
object Recorder {
    var running by mutableStateOf(false)
    @Volatile var startedAt = 0L
    private const val FLAG = "/data/local/tmp/.ashu_rec"
    private const val DIR = "/sdcard/Movies/Ashutool"

    fun start(): Boolean {
        if (running) return true
        val ts = System.currentTimeMillis()
        val ok = Root.ok(
            "mkdir -p $DIR", "touch $FLAG",
            "nohup sh -c 'n=1; while [ -e $FLAG ]; do screenrecord --time-limit 170 $DIR/ashu_${ts}_\$n.mp4; n=\$((n+1)); done' >/dev/null 2>&1 &"
        )
        if (ok) { startedAt = SystemClock.elapsedRealtime(); running = true }
        return ok
    }

    fun stop(): Boolean {
        Root.ok("rm -f $FLAG", "pkill -2 screenrecord")
        running = false
        return true
    }

    /** Pick up a recording that kept running after the app was killed. */
    fun sync() {
        running = Root.run("[ -e $FLAG ] && echo y").firstOrNull()?.trim() == "y"
        if (running && startedAt == 0L) startedAt = SystemClock.elapsedRealtime()
    }
}

// ============================================================ Background control

/** Per-app background rules. Flags: 1 restrict background, 2 stop when I leave, 4 stop when screen turns off, 8 never stop. */
object BgControl {
    fun flags(ctx: Context): Map<String, Int> = LockStore.pairsOf(ctx, "bg_flags")

    fun setFlags(ctx: Context, pkg: String, f: Int): Boolean {
        if (Safety.isProtected(ctx, pkg)) return false
        val old = flags(ctx)[pkg] ?: 0
        if ((f and 1) != (old and 1)) {
            if ((f and 1) != 0) Root.ok("cmd appops set $pkg RUN_ANY_IN_BACKGROUND ignore", "am set-standby-bucket $pkg restricted")
            else Root.ok("cmd appops set $pkg RUN_ANY_IN_BACKGROUND allow", "am set-standby-bucket $pkg active")
        }
        LockStore.putPair(ctx, "bg_flags", pkg, if (f == 0) -1 else f)
        return true
    }

    fun thirdParty(ctx: Context): List<String> = Root.run("pm list packages -3")
        .map { it.trim().removePrefix("package:") }
        .filter { Safety.validPkg(it) && !Safety.isProtected(ctx, it) }

    /** Called when the screen turns off. */
    fun screenOff(ctx: Context): Int {
        val fl = flags(ctx)
        val all = LockStore.bool(ctx, "bg_all_off", false)
        val list = if (all) thirdParty(ctx).filter { ((fl[it] ?: 0) and 8) == 0 }
        else fl.filter { (it.value and 4) != 0 }.keys.filter { Safety.validPkg(it) && !Safety.isProtected(ctx, it) }
        if (list.isNotEmpty()) Root.ok(*list.map { "am force-stop $it" }.toTypedArray())
        return list.size
    }
}

// ======================================================================== Calls

object Calls {
    /** Name or number of the caller, read from the dialer's notification. Empty when unknown. */
    var caller by mutableStateOf("")
    var state by mutableIntStateOf(TelephonyManager.CALL_STATE_IDLE)
    var speaker by mutableStateOf(false)
    var muted by mutableStateOf(false)
    @Volatile var changedAt = 0L
    @Volatile var startedAt = 0L
    @Volatile var speakerForced = false

    fun answer(ctx: Context): Boolean = try {
        ctx.getSystemService(TelecomManager::class.java).acceptRingingCall()
        true
    } catch (e: Exception) { Root.ok("input keyevent 5") }

    fun end(ctx: Context): Boolean = try {
        ctx.getSystemService(TelecomManager::class.java).endCall()
    } catch (e: Exception) { Root.ok("input keyevent 6") }

    @Suppress("DEPRECATION")
    fun setSpeaker(ctx: Context, on: Boolean) {
        val am = ctx.getSystemService(AudioManager::class.java)
        // Android 12 and later route a call by communication device; the old switch alone is ignored there
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            try {
                if (on) {
                    val dev = am.availableCommunicationDevices.firstOrNull { it.type == android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                    if (dev != null) am.setCommunicationDevice(dev)
                } else am.clearCommunicationDevice()
            } catch (_: Exception) {}
        }
        am.isSpeakerphoneOn = on
        speaker = on
        speakerForced = on
    }

    fun setMute(ctx: Context, on: Boolean) {
        ctx.getSystemService(AudioManager::class.java).isMicrophoneMute = on
        muted = on
    }

    /** True while a call is ringing, or within three seconds of it being answered. */
    fun recentActive(): Boolean =
        state == TelephonyManager.CALL_STATE_RINGING ||
            (state == TelephonyManager.CALL_STATE_OFFHOOK && SystemClock.elapsedRealtime() - changedAt < 3000)
}

/** Listens for call state changes. Needs the phone state permission, which Ashutool grants itself through root. */
class CallWatcher(private val ctx: Context, private val onState: (Int) -> Unit) {
    private var token: Any? = null

    val registered: Boolean get() = token != null

    @Suppress("DEPRECATION")
    fun start(): Boolean {
        if (token != null) return true
        return try {
            val tm = ctx.getSystemService(TelephonyManager::class.java)
            if (Build.VERSION.SDK_INT >= 31) {
                val cb = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                    override fun onCallStateChanged(state: Int) { onState(state) }
                }
                tm.registerTelephonyCallback(ctx.mainExecutor, cb)
                token = cb
            } else {
                val l = object : PhoneStateListener() {
                    override fun onCallStateChanged(state: Int, phoneNumber: String?) { onState(state) }
                }
                tm.listen(l, PhoneStateListener.LISTEN_CALL_STATE)
                token = l
            }
            true
        } catch (e: Exception) { false }
    }

    @Suppress("DEPRECATION")
    fun stop() {
        try {
            val tm = ctx.getSystemService(TelephonyManager::class.java)
            val t = token
            if (Build.VERSION.SDK_INT >= 31 && t is TelephonyCallback) tm.unregisterTelephonyCallback(t)
            else if (t is PhoneStateListener) tm.listen(t, PhoneStateListener.LISTEN_NONE)
        } catch (_: Exception) {}
        token = null
    }
}

// =============================================================== Battery saving

/** Optional battery savers. Everything they change is saved first and restored when the screen turns on. */
object Saver {
    @Volatile var dozed = false
    @Volatile var saverOn = false

    fun screenOff(ctx: Context) {
        if (LockStore.bool(ctx, "bs_cpu", false)) capCpu(ctx)
    }

    fun screenOn(ctx: Context) {
        if (dozed) { Root.ok("dumpsys deviceidle unforce"); dozed = false }
        restoreCpu(ctx)
    }

    fun doze() {
        if (Root.ok("dumpsys deviceidle force-idle")) dozed = true
    }

    private fun capCpu(ctx: Context) {
        val pols = Sys.policies()
        if (pols.isEmpty()) return
        if (LockStore.str(ctx, "bs_prev", "").isEmpty()) {
            LockStore.setStr(ctx, "bs_prev", pols.joinToString(";") { "${it.id}:${it.gov}:${it.minF}:${it.maxF}" })
        }
        pols.forEach { p ->
            if ("powersave" in p.govs) Sys.setGov(p, "powersave")
            val mid = p.freqs.getOrNull(p.freqs.size / 2)
            if (mid != null) Sys.setRange(p, p.freqs.first(), mid)
        }
    }

    fun restoreCpu(ctx: Context) {
        val saved = LockStore.str(ctx, "bs_prev", "")
        if (saved.isEmpty()) return
        val pols = Sys.policies().associateBy { it.id }
        for (e in saved.split(";")) {
            val p = e.split(":")
            if (p.size != 4) continue
            val pol = pols[p[0].toIntOrNull() ?: continue] ?: continue
            val mn = p[2].toIntOrNull() ?: continue
            val mx = p[3].toIntOrNull() ?: continue
            Sys.setGov(pol, p[1])
            Sys.setRange(pol, mn, mx)
        }
        LockStore.setStr(ctx, "bs_prev", "")
    }

    /** Turns battery saver on at a chosen level and off again after charging. */
    fun auto(ctx: Context, s: Snap) {
        if (!LockStore.bool(ctx, "bs_auto", false)) return
        val th = LockStore.int(ctx, "bs_th", 20).coerceIn(5, 60)
        if (s.batt.level <= th && !s.batt.charging && !saverOn) {
            saverOn = Root.ok("settings put global low_power 1")
        } else if (saverOn && (s.batt.charging || s.batt.level >= th + 5)) {
            Root.ok("settings put global low_power 0")
            saverOn = false
        }
    }
}
