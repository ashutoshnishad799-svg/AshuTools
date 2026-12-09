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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ---------------------------------------------------------------- what Home shows

/** Which cards the home screen shows and in what order, and which shortcuts sit on it. The user changes both in Customize home. */
object HomeCfg {
    val ALL = listOf("battery", "stats", "tools", "pins", "boost", "cpu", "ram")
    private val DEFAULT = listOf("battery", "stats", "pins", "boost")
    private val DEFAULT_PINS = listOf(P.MANAGER, P.CPU, P.MEMORY, P.THERMAL, P.GAMES, P.LOCK, P.WIDGETS, P.SETTINGS)

    fun title(key: String): String = when (key) {
        "battery" -> "Battery"
        "stats" -> "CPU, RAM and heat"
        "tools" -> "Quick tools"
        "pins" -> "Shortcuts"
        "boost" -> "Boost"
        "cpu" -> "CPU graph"
        "ram" -> "RAM graph"
        else -> key
    }

    fun cards(ctx: android.content.Context): List<String> =
        LockStore.str(ctx, "home_cards", DEFAULT.joinToString(",")).split(",").filter { it in ALL }.distinct()

    fun setCards(ctx: android.content.Context, l: List<String>) = LockStore.setStr(ctx, "home_cards", l.joinToString(","))

    fun pins(ctx: android.content.Context): List<P> {
        val raw = LockStore.str(ctx, "home_pins", DEFAULT_PINS.joinToString(",") { it.name })
        return raw.split(",").mapNotNull { n -> P.entries.firstOrNull { it.name == n } }.distinct()
    }

    fun setPins(ctx: android.content.Context, l: List<P>) = LockStore.setStr(ctx, "home_pins", l.joinToString(",") { it.name })

    /** Screens that can be pinned: every real screen, not the hubs. */
    val pinnable: List<P> = P.entries.filter { it != P.HOME && it != P.APPS && it != P.SYSTEM && it != P.MORE && it != P.EDITHOME }
}

// ---------------------------------------------------------------------- Home

@Composable
fun HomePage(root: Boolean?) {
    val s by Monitor.snap.collectAsState()
    val ctx = LocalContext.current
    val go = LocalGo.current
    val scope = rememberCoroutineScope()
    val cards = remember { HomeCfg.cards(ctx) }
    val pins = remember { HomeCfg.pins(ctx) }
    var boosting by remember { mutableStateOf(false) }
    val doBoost: () -> Unit = {
        if (!boosting) scope.launch {
            boosting = true
            val r = withContext(Dispatchers.IO) {
                val before = Sys.availMb(ctx)
                val n = Sys.boost(ctx)
                delay(800)
                n to (Sys.availMb(ctx) - before)
            }
            boosting = false
            toast(ctx, if (r.second > 0) "Stopped ${r.first} apps, freed ${r.second} MB" else "Stopped ${r.first} apps")
        }
    }
    val b = s.batt
    val rate = s.ratePh?.let { "${if (it > 0) "+" else ""}${"%.1f".format(it)}% per hour" } ?: "measuring"
    val live = MonitorService.instance != null

    Page(
        "Ashutool", "Version ${BuildConfig.VERSION_NAME}", GTeal, Icons.Outlined.Bolt,
        action = { CircleBtn(Icons.Outlined.Dashboard, "Customize home") { go(P.EDITHOME) } }
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RootChip(root)
                Spacer(Modifier.width(10.dp))
                Box(Modifier.size(7.dp).clip(CircleShape).background(if (live) GGreen.a else Danger))
                Spacer(Modifier.width(6.dp))
                Text(if (live) "Monitor live" else "Monitor stopped", color = TextLo, fontSize = 12.sp)
            }
        }
        if (Guard.safe) item {
            Glass {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GradIcon(Icons.Outlined.Shield, GRed, 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Safe mode", color = TextHi, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("The service restarted repeatedly, so auto features are paused.", color = TextLo, fontSize = 12.sp)
                    }
                    GradButton("Resume", GTeal) { Guard.safe = false; LockStore.setStr(ctx, "starts", "") }
                }
            }
        }
        for (key in cards) {
            when (key) {
                "battery" -> item {
                    Glass(radius = 28.dp, pad = 18.dp, onClick = { go(P.BATTERY) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Gauge(
                                b.level / 100f, "${b.level}%", if (b.charging) "Charging" else "Battery",
                                if (b.charging) Icons.Outlined.BatteryChargingFull else Icons.Outlined.BatteryFull,
                                if (b.level <= 15 && !b.charging) GRed else GGreen, dia = 116.dp
                            )
                            Spacer(Modifier.width(18.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                HomeFact("Current", "${b.ma} mA")
                                HomeFact("Temperature", "${"%.1f".format(b.tempC)}\u00B0C")
                                HomeFact(if (b.charging) "Charge rate" else "Use rate", rate)
                            }
                        }
                    }
                }
                "stats" -> item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HomeNumber("CPU", "${s.cpu.toInt()}%", Icons.Outlined.Memory, GTeal, Modifier.weight(1f)) { go(P.CPU) }
                        HomeNumber("RAM", "${s.ramPct.toInt()}%", Icons.Outlined.DeveloperBoard, GTeal, Modifier.weight(1f)) { go(P.MEMORY) }
                        HomeNumber("Heat", "${s.cpuTemp.toInt()}\u00B0C", Icons.Outlined.Thermostat, tempGrad(s.cpuTemp), Modifier.weight(1f)) { go(P.THERMAL) }
                    }
                }
                "tools" -> item { QuickToolsCard() }
                "pins" -> item {
                    Glass {
                        SectionTitle("Shortcuts")
                        if (pins.isEmpty()) Hint("Nothing pinned. Choose shortcuts in Customize home.")
                        pins.chunked(4).forEach { row ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                row.forEach { p -> Shortcut(p, Modifier.weight(1f)) { go(p) } }
                                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
                "boost" -> item {
                    Glass(onClick = doBoost) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GradIcon(Icons.Outlined.Bolt, GFire, 44.dp)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(if (boosting) "Boosting..." else "Boost", color = TextHi, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                Text("Closes other apps and frees memory.", color = TextLo, fontSize = 12.sp)
                            }
                        }
                    }
                }
                "cpu" -> item { Glass { SectionTitle("CPU load", "recent"); LineChart(s.cpuHist, GTeal, maxV = 100f) } }
                "ram" -> item { Glass { SectionTitle("Memory use", "recent"); LineChart(s.ramHist, GTeal, maxV = 100f) } }
                else -> {}
            }
        }
        item { CreditFooter() }
    }
}

@Composable
private fun Shortcut(p: P, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.bounceClick(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        GradIcon(p.icon, GTeal, 46.dp)
        Text(
            p.label, color = TextHi, fontSize = 11.sp, maxLines = 2, textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp)
        )
    }
}

@Composable
private fun HomeFact(label: String, value: String) {
    Column {
        Text(value, color = TextHi, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(label, color = TextLo, fontSize = 11.sp)
    }
}

@Composable
private fun HomeNumber(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, grad: Grad, modifier: Modifier, onClick: () -> Unit) {
    Glass(modifier, radius = 22.dp, pad = 12.dp, onClick = onClick) {
        GradIcon(icon, grad, 30.dp)
        Spacer(Modifier.height(8.dp))
        Text(value, color = TextHi, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, color = TextLo, fontSize = 11.sp)
    }
}

// ------------------------------------------------------------- customize home

@Composable
fun EditHomePage() {
    val ctx = LocalContext.current
    val cards = remember { mutableStateListOf<String>().apply { addAll(HomeCfg.cards(ctx)) } }
    val pins = remember { mutableStateListOf<P>().apply { addAll(HomeCfg.pins(ctx)) } }
    fun save() {
        HomeCfg.setCards(ctx, cards.toList())
        HomeCfg.setPins(ctx, pins.toList())
    }
    fun move(i: Int, by: Int) {
        val j = i + by
        if (i in cards.indices && j in cards.indices) {
            val t = cards[i]
            cards[i] = cards[j]
            cards[j] = t
            save()
        }
    }
    Page("Customize home", "Choose what shows and in what order", GTeal, Icons.Outlined.Dashboard) {
        item { GroupLabel("On your home screen") }
        if (cards.isEmpty()) item { Glass { Hint("Nothing is shown. Add a card below.") } }
        itemsIndexed(cards.toList(), key = { _, k -> k }) { i, k ->
            Glass(radius = 18.dp, pad = 10.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(HomeCfg.title(k), color = TextHi, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f).padding(start = 6.dp))
                    SmallBtn(Icons.Outlined.ArrowUpward, "Up", i > 0) { move(i, -1) }
                    SmallBtn(Icons.Outlined.ArrowDownward, "Down", i < cards.size - 1) { move(i, 1) }
                    SmallBtn(Icons.Outlined.Close, "Hide", true) { cards.remove(k); save() }
                }
            }
        }
        val rest = HomeCfg.ALL.filter { it !in cards }
        if (rest.isNotEmpty()) {
            item { GroupLabel("Available") }
            itemsIndexed(rest, key = { _, k -> "x$k" }) { _, k ->
                Glass(radius = 18.dp, pad = 10.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(HomeCfg.title(k), color = TextLo, fontSize = 15.sp, modifier = Modifier.weight(1f).padding(start = 6.dp))
                        SmallBtn(Icons.Outlined.Add, "Add", true) { cards.add(k); save() }
                    }
                }
            }
        }
        item { GroupLabel("Shortcuts") }
        item {
            Glass {
                Text("Pick up to 8 screens for the Shortcuts card.", color = TextLo, fontSize = 12.sp, modifier = Modifier.padding(bottom = 10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HomeCfg.pinnable.forEach { p ->
                        Chip(p.label, p in pins, GTeal) {
                            if (p in pins) pins.remove(p) else if (pins.size < 8) pins.add(p) else toast(ctx, "Eight shortcuts at most")
                            save()
                        }
                    }
                }
            }
        }
        item {
            ActionRow(Icons.Outlined.Restore, GTeal, "Reset home", "Put cards and shortcuts back as they were", {
                LockStore.remove(ctx, "home_cards", "home_pins")
                cards.clear(); cards.addAll(HomeCfg.cards(ctx))
                pins.clear(); pins.addAll(HomeCfg.pins(ctx))
            })
        }
    }
}

@Composable
private fun SmallBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, enabled: Boolean, onClick: () -> Unit) {
    Box(Modifier.padding(start = 4.dp).bounceClick(enabled = enabled, onClick = onClick).size(36.dp), contentAlignment = Alignment.Center) {
        Icon(icon, desc, tint = if (enabled) TextHi else TextLo.copy(alpha = 0.35f), modifier = Modifier.size(20.dp))
    }
}

// ----------------------------------------------------------------------- hubs

/** A line that opens a screen: its icon, its name, one line about it, and a live value on the right. */
@Composable
fun DoorRow(page: P, sub: String, value: String = "") {
    val go = LocalGo.current
    Glass(radius = 20.dp, pad = 14.dp, onClick = { go(page) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GradIcon(page.icon, GTeal, 42.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(page.label, color = TextHi, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(sub, color = TextLo, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 1.dp))
            }
            if (value.isNotEmpty()) {
                Text(value, color = Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Spacer(Modifier.width(4.dp))
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = TextLo, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun HubNumber(value: String, label: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = TextHi, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, color = TextLo, fontSize = 12.sp)
    }
}

@Composable
fun AppsHub() {
    val ctx = LocalContext.current
    val apps by rememberApps()
    val list = apps
    val locked = remember { LockStore.locked(ctx).size }
    val hidden = remember { LockStore.hideModes(ctx).size }
    val blocked = remember { LockStore.netModes(ctx).size }
    val removed = remember { LockStore.set(ctx, "removed").size }
    val limits = remember { Limits.all(ctx).size }
    Page("Apps", "Manage, protect and control your apps", GTeal, Icons.Outlined.GridView) {
        item {
            Glass {
                Row(Modifier.fillMaxWidth()) {
                    HubNumber(if (list == null) "-" else list.count { !it.system }.toString(), "Your apps", Modifier.weight(1f))
                    HubNumber(locked.toString(), "Locked", Modifier.weight(1f))
                    HubNumber(hidden.toString(), "Hidden", Modifier.weight(1f))
                }
            }
        }
        item { GroupLabel("Manage") }
        item { DoorRow(P.MANAGER, "Open, stop, clean or remove any app") }
        item { DoorRow(P.APPCLEAN, "Clear cache or data, one app or all", "") }
        item { DoorRow(P.APPREMOVE, "Remove apps and bring them back", if (removed > 0) "$removed removed" else "") }
        item { GroupLabel("Protect") }
        item { DoorRow(P.LOCK, "PIN, pattern or fingerprint for apps", if (locked > 0) "$locked locked" else "Off") }
        item { DoorRow(P.HIDE, "Freeze or hide apps behind a dial code", if (hidden > 0) "$hidden hidden" else "") }
        item { DoorRow(P.NETWORK, "Block mobile data or Wi-Fi per app", if (blocked > 0) "$blocked blocked" else "") }
        item { GroupLabel("Control") }
        item { DoorRow(P.USAGE, "Screen time, app limits and the reels blocker", if (limits > 0) "$limits limits" else "") }
        item { CreditFooter() }
    }
}

@Composable
fun SystemHub() {
    val s by Monitor.snap.collectAsState()
    Page("System", "Speed, memory, heat and the phone itself", GTeal, Icons.Outlined.Speed) {
        item {
            Glass {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Gauge(s.cpu / 100f, "${s.cpu.toInt()}%", "CPU", Icons.Outlined.Memory, GTeal, dia = 84.dp)
                    Gauge(s.ramPct / 100f, "${s.ramPct.toInt()}%", "RAM", Icons.Outlined.DeveloperBoard, GTeal, dia = 84.dp)
                    Gauge(s.cpuTemp / 90f, "${s.cpuTemp.toInt()}\u00B0", "Heat", Icons.Outlined.Thermostat, tempGrad(s.cpuTemp), dia = 84.dp)
                }
            }
        }
        item { GroupLabel("Processor") }
        item { DoorRow(P.CPU, "Load and every core live", "${s.cpu.toInt()}%") }
        item { DoorRow(P.CPUCTRL, "Governor and frequency for each cluster", s.gov) }
        item { DoorRow(P.THERMAL, "Sensors and heat by app", "${s.cpuTemp.toInt()}\u00B0C") }
        item { GroupLabel("Memory and storage") }
        item { DoorRow(P.MEMORY, "RAM use, cache and history", "${s.ramPct.toInt()}%") }
        item { DoorRow(P.SWAP, "zRAM switch and swappiness") }
        item { DoorRow(P.STORAGE, "Space used on every volume") }
        item { GroupLabel("Phone") }
        item { DoorRow(P.PROCESSES, "What is running, and stop it") }
        item { DoorRow(P.DISPLAY, "Density, animation speed and refresh") }
        item { DoorRow(P.HEALTH, "Battery health, cycles and storage life") }
        item { DoorRow(P.DEVICE, "Model, kernel, build and uptime") }
        item { GroupLabel("Tools") }
        item { DoorRow(P.LOGS, "Logcat and kernel log, filter and copy") }
        item { DoorRow(P.WAKE, "What keeps the phone awake") }
        item { DoorRow(P.WIFI, "Saved networks and their passwords") }
        item { CreditFooter() }
    }
}

@Composable
fun MoreHub() {
    Page("More", "Games, calls, island, widgets and looks", GTeal, Icons.Outlined.MoreHoriz) {
        item { DoorRow(P.FIND, "Find any screen or tool by name") }
        item { GroupLabel("Play") }
        item { DoorRow(P.GAMES, "Game mode, side bar and performance") }
        item { DoorRow(P.CALLS, "A small floating call control") }
        item { GroupLabel("Look and sound") }
        item { DoorRow(P.ISLAND, "Calls, music and charging at the top") }
        item { DoorRow(P.SOUND, "A clean volume panel and sound modes") }
        item { DoorRow(P.WIDGETS, "Home screen widgets, tiles and tools") }
        item { GroupLabel("Make it yours") }
        item { DoorRow(P.EDITHOME, "Choose and order the home cards") }
        item { DoorRow(P.LOOK, "Accent, glass, corners and background") }
        item { DoorRow(P.SETTINGS, "Permissions, safety, backup and about") }
        item { CreditFooter() }
    }
}
