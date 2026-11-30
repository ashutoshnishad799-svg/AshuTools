/*
 * Ashutool - root toolkit for custom ROMs
 * Copyright (C) 2026 Ashutosh Nishad
 * Telegram: @ashutosh_07x (https://t.me/ashutosh_07x)
 *
 * Free software under the GNU GPL v3.0 or later, with the attribution terms in NOTICE.
 * Keep this header and the author credit in every copy and modified version.
 */

@file:OptIn(ExperimentalLayoutApi::class)

package com.ashu.ashutool

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.*
import kotlin.math.abs

// ---------------------------------------------------------------- Tasks

@Composable
fun ProcessesPage() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var list by remember { mutableStateOf<List<Triple<String, String, Int>>?>(null) }
    var stop by remember { mutableStateOf<Triple<String, String, Int>?>(null) }
    WhileVisible {
        while (true) {
            list = withContext(Dispatchers.IO) { Sys.runningApps(ctx) }
            delay(4000)
        }
    }
    Page("Tasks", "Downloaded apps running now", GPink, Icons.Outlined.Terminal) {
        item { Glass { Hint("Only apps you installed are listed. System apps, the launcher, keyboard and dialer are hidden on purpose, so nothing important can be closed by mistake.") } }
        val l = list
        if (l == null) item { Hint("Reading running apps") }
        else if (l.isEmpty()) item { Hint("No downloaded app is running in the background.") }
        else {
            val top = l.first().third.coerceAtLeast(1)
            items(l, key = { it.first }) { t ->
                Glass(Modifier.animateItem(), radius = 18.dp, pad = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(t.first, 38.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row {
                                Text(t.second, color = TextHi, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text("${t.third} MB", color = TextLo, fontSize = 13.sp)
                            }
                            Spacer(Modifier.height(7.dp))
                            Bar(t.third.toFloat() / top, GPink)
                        }
                        Spacer(Modifier.width(10.dp))
                        GlassButton(Icons.Outlined.Stop, "Stop", Warn) { stop = t }
                    }
                }
            }
        }
    }
    stop?.let { t ->
        ConfirmDialog("Stop app", "Stop ${t.second}? It may lose unsaved data.", "Stop", true, onConfirm = {
            stop = null
            scope.launch {
                val r = withContext(Dispatchers.IO) { Apps.forceStop(ctx, t.first) }
                toast(ctx, if (r) "${t.second} stopped" else "Could not stop app")
                list = withContext(Dispatchers.IO) { Sys.runningApps(ctx) }
            }
        }, onDismiss = { stop = null })
    }
}

// ------------------------------------------------------------- Notification

@Composable
fun NotifyPage() {
    val ctx = LocalContext.current
    val s by Monitor.snap.collectAsState()
    var rev by remember { mutableIntStateOf(0) }
    var interval by remember { mutableIntStateOf(LockStore.int(ctx, "n_interval", 2000)) }
    val (title, body) = remember(s, rev) { statsLines(ctx, s) }
    val bump: () -> Unit = { rev++ }

    Page("Notification", "Live stats in the status panel", GCyan, Icons.Outlined.Notifications) {
        item {
            Glass {
                SectionTitle("Preview")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GradIcon(Icons.Outlined.Bolt, GTeal, 26.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Ashutool", color = TextLo, fontSize = 12.sp)
                }
                Spacer(Modifier.height(8.dp))
                Text(title, color = TextHi, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(body, color = TextLo, fontSize = 13.sp)
            }
        }
        item { NotificationAllowedCard() }
        item {
            var mode by remember { mutableIntStateOf(LockStore.int(ctx, "n_mode", 0)) }
            Glass {
                SectionTitle("Style", when (mode) { 1 -> "Minimal"; 2 -> "Detailed"; else -> "Standard" })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Standard", mode == 0, GCyan) { mode = 0; LockStore.setInt(ctx, "n_mode", 0); bump() }
                    Chip("Minimal", mode == 1, GCyan) { mode = 1; LockStore.setInt(ctx, "n_mode", 1); bump() }
                    Chip("Detailed", mode == 2, GCyan) { mode = 2; LockStore.setInt(ctx, "n_mode", 2); bump() }
                }
                Text(
                    when (mode) {
                        1 -> "Minimal keeps only the processor, the drain and the screen on and off. A short notification that fits on every phone."
                        2 -> "Detailed shows every line and explains each one, with more numbers (since you unplugged, voltage, power, capacity). It is long, so open the notification fully."
                        else -> "Standard is the Battery Guru way: the current and the time left on top, the processor, the drain, the screen on and off with the battery each used, deep sleep and awake. It fits your phone by hiding the least important lines."
                    },
                    color = TextLo, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp)
                )
                Spacer(Modifier.height(10.dp))
                GlassButton(Icons.Outlined.DoneAll, "Turn every line on") {
                    listOf("n_on", "n_cpu", "n_temp", "n_ram", "n_ram_free", "n_batt", "n_drain", "n_screen", "n_remain", "n_watt", "n_freq")
                        .forEach { LockStore.setBool(ctx, it, true) }
                    LockStore.setInt(ctx, "n_mode", 0)
                    LockStore.setInt(ctx, "n_lines", 8)
                    mode = 0
                    bump()
                    toast(ctx, "Everything is on")
                }
            }
        }
        item {
            Glass {
                SectionTitle("What each line means")
                Text(
                    "Now: the current the battery gives or takes right now, the battery temperature, and the time left at this rate.\n" +
                        "CPU: the processor load and temperature, and the memory in use. Free RAM: the memory that is free, out of the total.\n" +
                        "Drain: percent of battery used per hour now, and the average of the last 24 hours. Active and Idle: the drain with the screen on and with it off.\n" +
                        "Screen On and Off: how long the screen was on or off since you unplugged, and how much battery each one used.\n" +
                        "Deep sleep and Awake: how much of the screen-off time the processor slept deeply, and how much it was kept awake. More deep sleep is better.\n" +
                        "The small line at the top shows the state, the level and a clock with the time since you unplugged.",
                    color = TextLo, fontSize = 12.sp
                )
            }
        }
        item { PrefSwitch("n_on", true, Icons.Outlined.Notifications, GCyan, "Show stats", "Turn off for a quiet notification", bump) }
        item { PrefSwitch("n_cpu", true, Icons.Outlined.Memory, GTeal, "CPU load", "Percent of total CPU time", bump) }
        item { PrefSwitch("n_temp", true, Icons.Outlined.Thermostat, GFire, "CPU temperature", "Hottest CPU sensor", bump) }
        item { PrefSwitch("n_ram", true, Icons.Outlined.DeveloperBoard, GViolet, "RAM use", "Percent of memory in use", bump) }
        item { PrefSwitch("n_ram_free", true, Icons.Outlined.DeveloperBoard, GViolet, "Free memory", "How much RAM is free, out of the total (for example 2.1 GB of 6.0 GB)", bump) }
        item { PrefSwitch("n_batt", true, Icons.Outlined.BatteryChargingFull, GGreen, "Battery", "Level, current and temperature", bump) }
        item { PrefSwitch("n_drain", true, Icons.Outlined.BatteryAlert, GFire, "Drain rate", "Percent per hour now, and the average of the last 24 hours next to it", bump) }
        item { PrefSwitch("n_screen", true, Icons.Outlined.PhoneAndroid, GBlue, "Screen time and deep sleep", "Screen on and off with the percent of battery each one used (for example 18 minutes, 2 percent), then deep sleep and awake", bump) }
        item { PrefSwitch("n_remain", true, Icons.Outlined.Timer, GGreen, "Time left", "Time left at the current rate, or time to full while charging", bump) }
        item { PrefSwitch("n_watt", true, Icons.Outlined.Bolt, GTeal, "Power in watts", "Charging or discharging power next to the current", bump) }
        item { PrefSwitch("n_sleep", false, Icons.Outlined.Bedtime, GViolet, "Deep sleep and uptime", "How much of the time the phone slept", bump) }
        item { PrefSwitch("n_storage", false, Icons.Outlined.SdStorage, GCyan, "Free storage", "Space left on data", bump) }
        item { PrefSwitch("n_freq", true, Icons.Outlined.Speed, GBlue, "Frequency and governor", "Fastest core and active governor. It is the first line to go when the notification is too long for the phone", bump) }
        item {
            var lines by remember { mutableIntStateOf(LockStore.int(ctx, "n_lines", 8)) }
            Glass {
                SectionTitle("Lines in the notification", if (lines == 0) "all" else "$lines")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(8 to "Auto", 6 to "6", 7 to "7", 0 to "All").forEach { (n, label) ->
                        Chip(label, lines == n, GCyan) { lines = n; LockStore.setInt(ctx, "n_lines", n); bump() }
                    }
                }
                Text(
                    "Phones cut a long notification. Auto keeps 8 lines and hides the frequency and governor first, then active and idle drain. Choose All if your phone shows everything.",
                    color = TextLo, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp)
                )
            }
        }
        item {
            Glass {
                SectionTitle("Update interval", "${interval / 1000} s")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1000, 2000, 3000, 5000).forEach {
                        Chip("${it / 1000} s", interval == it, GCyan) {
                            interval = it
                            LockStore.setInt(ctx, "n_interval", it)
                        }
                    }
                }
                Text("Shorter intervals use more battery.", color = TextLo, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
            }
        }
        item { PrefSwitch("boot", true, Icons.Outlined.PowerSettingsNew, GPink, "Start on boot", "Keeps app lock and the sidebar active after a restart") }
        item {
            PrefSwitch(
                "keep_alive", true, Icons.Outlined.Shield, GGreen, "Keep running after the app is closed",
                "If the phone stops Ashutool when you swipe it away, a tiny root helper starts it again within seconds. It uses almost no memory.",
                { Thread { Watchdog.sync(ctx) }.start() }
            )
        }
    }
}

// ------------------------------------------------------------------ Display

@Composable
private fun RevertDialog(onKeep: () -> Unit, onRevert: () -> Unit) {
    var left by remember { mutableIntStateOf(15) }
    LaunchedEffect(Unit) {
        while (left > 0) { delay(1000); left-- }
        onRevert()
    }
    AlertDialog(
        onDismissRequest = {},
        containerColor = DialogBg, titleContentColor = TextHi, textContentColor = TextLo,
        title = { Text("Keep this density?") },
        text = { Text("It goes back by itself in $left s if you do not confirm.") },
        confirmButton = { TextButton(onClick = onKeep) { Text("Keep", color = Accent) } },
        dismissButton = { TextButton(onClick = onRevert) { Text("Revert now", color = TextLo) } }
    )
}

@Composable
fun DisplayPage() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf<DisplayInfo?>(null) }
    var revertTo by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) { info = withContext(Dispatchers.IO) { Sys.display() } }
    fun run(label: String, f: () -> Boolean) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) { f() }
            toast(ctx, if (ok) "$label applied" else "$label failed")
            info = withContext(Dispatchers.IO) { Sys.display() }
        }
    }

    Page("Display", "Density, animations and touch", GCyan, Icons.Outlined.PhoneAndroid) {
        val i = info
        if (i == null) item { Hint("Reading display settings") }
        else {
            item {
                Glass {
                    SectionTitle("Density", "Now ${i.cur} dpi")
                    Text("Screen size ${i.size}   physical ${i.phys} dpi", color = TextLo, fontSize = 12.sp)
                    Text("A change asks you to confirm and goes back by itself after 15 seconds.", color = TextLo, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                    Spacer(Modifier.height(12.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(80, 90, 100, 110, 120).forEach { pct ->
                            val v = i.phys * pct / 100
                            Chip("$pct%  $v", i.cur == v, GCyan) {
                                if (i.phys > 0 && i.cur != v) {
                                    val prev = i.cur
                                    run("Density") { if (pct == 100) Sys.resetDensity() else Sys.setDensity(v) }
                                    revertTo = prev
                                }
                            }
                        }
                    }
                }
            }
            item {
                Glass {
                    SectionTitle("Animation speed", "Window, transition, animator")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0f to "Off", 0.5f to "0.5x", 1f to "1x", 1.5f to "1.5x", 2f to "2x").forEach { (v, l) ->
                            Chip(l, abs(i.anim - v) < 0.01f, GBlue) { run("Animations") { Sys.setAnim(v) } }
                        }
                    }
                }
            }
            item {
                SwitchRow(Icons.Outlined.TouchApp, GPink, "Show touches", "Draw a dot where the screen is touched", i.touches) {
                    run("Show touches") { Root.ok("settings put system show_touches ${if (it) 1 else 0}") }
                }
            }
            item {
                SwitchRow(Icons.Outlined.WbSunny, GFire, "Stay awake while charging", "Keep the screen on when plugged in", i.awake) {
                    run("Stay awake") { Root.ok("settings put global stay_on_while_plugged_in ${if (it) 7 else 0}") }
                }
            }
        }
    }

    revertTo?.let { prev ->
        RevertDialog(
            onKeep = { revertTo = null },
            onRevert = {
                revertTo = null
                val phys = info?.phys ?: 0
                run("Density") { if (prev == phys || prev <= 0) Sys.resetDensity() else Sys.setDensity(prev) }
            }
        )
    }
}

// ------------------------------------------------------------------ Storage

@Composable
fun StoragePage() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var vols by remember { mutableStateOf<List<Vol>?>(null) }
    LaunchedEffect(Unit) { vols = withContext(Dispatchers.IO) { Sys.volumes() } }

    Page("Storage", "Space, TRIM and cache cleanup", GBlue, Icons.Outlined.SdStorage) {
        val v = vols
        if (v == null) item { Hint("Reading storage") }
        else {
            val data = v.firstOrNull { it.path == "/data" }
            if (data != null) {
                val used = data.total - data.free
                item {
                    Glass {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Gauge(used.toFloat() / data.total, "${used * 100 / data.total}%", "Data used", Icons.Outlined.SdStorage, GBlue, dia = 120.dp)
                            Spacer(Modifier.width(20.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(fmtBytes(data.free), color = TextHi, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                                Text("free of ${fmtBytes(data.total)}", color = TextLo, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
            item {
                Glass {
                    SectionTitle("Partitions")
                    v.forEach {
                        Column(Modifier.padding(vertical = 6.dp)) {
                            Row {
                                Text(it.label, color = TextHi, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                Text("${fmtBytes(it.total - it.free)} of ${fmtBytes(it.total)}", color = TextLo, fontSize = 12.sp)
                            }
                            Spacer(Modifier.height(6.dp))
                            Bar((it.total - it.free).toFloat() / it.total, GBlue)
                        }
                    }
                }
            }
        }
        item {
            ActionRow(Icons.Outlined.DeleteSweep, GPink, "Clear all app caches", "Trim cache for every installed app", {
                scope.launch {
                    val ok = withContext(Dispatchers.IO) { Root.ok("pm trim-caches 999999999999") }
                    toast(ctx, if (ok) "Caches cleared" else "Could not clear caches")
                    vols = withContext(Dispatchers.IO) { Sys.volumes() }
                }
            })
        }
        item {
            ActionRow(Icons.Outlined.CleaningServices, GCyan, "Run TRIM", "Start storage maintenance now", {
                scope.launch {
                    val ok = withContext(Dispatchers.IO) { Root.ok("sm idle-maint run") }
                    toast(ctx, if (ok) "Maintenance started" else "Could not start maintenance")
                }
            })
        }
    }
}

// -------------------------------------------------------------------- Power

@Composable
fun PowerPage() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var saver by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Pair<String, String>?>(null) }
    LaunchedEffect(Unit) {
        saver = withContext(Dispatchers.IO) { Root.run("settings get global low_power").firstOrNull()?.trim() == "1" }
    }
    fun run(label: String, vararg cmd: String) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) { Root.ok(*cmd) }
            toast(ctx, if (ok) "$label done" else "$label failed")
        }
    }

    Page("Power", "Doze, restart and reboot", GRed, Icons.Outlined.PowerSettingsNew) {
        item {
            SwitchRow(Icons.Outlined.BatteryStd, GGreen, "Battery saver", "Limit background work", saver) {
                saver = it
                run("Battery saver", "settings put global low_power ${if (it) 1 else 0}")
            }
        }
        item { ActionRow(Icons.Outlined.Bedtime, GBlue, "Force Doze", "Put the device into deep idle now", { run("Force Doze", "dumpsys deviceidle force-idle") }) }
        item { ActionRow(Icons.Outlined.WbSunny, GFire, "Exit Doze", "Return to the normal power state", { run("Exit Doze", "dumpsys deviceidle unforce") }) }
        item { ActionRow(Icons.Outlined.PhoneAndroid, GCyan, "Restart System UI", "Reload status bar and shade", { run("Restart System UI", "killall com.android.systemui") }) }
        item { ActionRow(Icons.Outlined.Refresh, GFire, "Soft reboot", "Restart the Android framework only", { confirm = "Soft reboot" to "setprop ctl.restart zygote" }) }
        item { ActionRow(Icons.Outlined.RestartAlt, GRed, "Reboot", "Restart the device", { confirm = "Reboot" to "reboot" }) }
        item { ActionRow(Icons.Outlined.SettingsBackupRestore, GRed, "Reboot to recovery", "Restart into recovery mode", { confirm = "Reboot to recovery" to "reboot recovery" }) }
        item { ActionRow(Icons.Outlined.Terminal, GRed, "Reboot to bootloader", "Restart into fastboot", { confirm = "Reboot to bootloader" to "reboot bootloader" }) }
        item { ActionRow(Icons.Outlined.PowerSettingsNew, GRed, "Power off", "Shut the device down", { confirm = "Power off" to "reboot -p" }) }
    }

    confirm?.let { (label, cmd) ->
        ConfirmDialog(label, "Save your work first. This takes effect immediately.", label, true, onConfirm = {
            confirm = null
            run(label, cmd)
        }, onDismiss = { confirm = null })
    }
}

// ------------------------------------------------------------------- Device

@Composable
fun DevicePage() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var seTarget by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) { info = withContext(Dispatchers.IO) { Sys.device() } }

    Page("Device", "ROM, kernel and security", GViolet, Icons.Outlined.Info) {
        val list = info
        if (list == null) item { Hint("Reading device info") }
        else {
            val enforcing = list.firstOrNull { it.first == "SELinux" }?.second.equals("Enforcing", true)
            item {
                SwitchRow(Icons.Outlined.Security, GTeal, "SELinux enforcing", "Permissive lowers security until the next reboot", enforcing) { seTarget = it }
            }
            item {
                Glass {
                    SectionTitle("System")
                    list.forEach { (k, v) ->
                        InfoRow(k, if (k == "Uptime") Sys.fmtUptime(v.toLongOrNull() ?: 0L) else v)
                    }
                }
            }
        }
    }

    seTarget?.let { on ->
        ConfirmDialog(
            if (on) "Enable SELinux" else "Disable SELinux",
            if (on) "Switch SELinux to enforcing mode?" else "Permissive mode lowers system security until the next reboot.",
            if (on) "Enable" else "Disable", !on,
            onConfirm = {
                seTarget = null
                scope.launch {
                    val ok = withContext(Dispatchers.IO) { Root.ok("setenforce ${if (on) 1 else 0}") }
                    toast(ctx, if (ok) "SELinux updated" else "Could not change SELinux")
                    info = withContext(Dispatchers.IO) { Sys.device() }
                }
            },
            onDismiss = { seTarget = null }
        )
    }
}


/** Says so when the system blocks the notification of Ashutool, and offers the way to allow it. */
@Composable
private fun NotificationAllowedCard() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var allowed by remember { mutableStateOf(androidx.core.app.NotificationManagerCompat.from(ctx).areNotificationsEnabled()) }
    LaunchedEffect(Unit) {
        while (true) {
            allowed = androidx.core.app.NotificationManagerCompat.from(ctx).areNotificationsEnabled()
            kotlinx.coroutines.delay(1500L)
        }
    }
    if (!allowed) {
        Glass {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Warning, null, tint = Danger, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    "Notifications are blocked for Ashutool, so the live notification cannot show in the notification panel.",
                    color = TextHi, fontSize = 13.sp, modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            GlassButton(Icons.Outlined.Notifications, "Allow notifications") {
                scope.launch {
                    withContext(Dispatchers.IO) { Root.ok("pm grant ${ctx.packageName} android.permission.POST_NOTIFICATIONS") }
                    if (!androidx.core.app.NotificationManagerCompat.from(ctx).areNotificationsEnabled()) {
                        ctx.startActivity(
                            android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }
            }
        }
    }
}
