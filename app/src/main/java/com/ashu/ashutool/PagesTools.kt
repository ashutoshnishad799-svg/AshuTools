/*
 * Ashutool - root toolkit for custom ROMs
 * Copyright (C) 2026 Ashutosh Nishad
 * Telegram: @ashutosh_07x (https://t.me/ashutosh_07x)
 *
 * Free software under the GNU GPL v3.0 or later, with the attribution terms in NOTICE.
 * Keep this header and the author credit in every copy and modified version.
 */

package com.ashu.ashutool

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * Four small tools: Logs, Wakelocks, Wi-Fi passwords and a search over every screen.
 * Everything here only reads from the system. The one command that changes something is "Clear" in Logs, which empties the log buffer.
 * No command is built from text the user types: the commands are fixed, and typed text only filters what was already read.
 */

/** What the tools read, and how it is parsed. */
object ToolsData {
    /** One held wakelock: the kind, its tag and the app that holds it. */
    class Wake(val kind: String, val tag: String, val who: String)

    /** A saved Wi-Fi network. [pass] is null for an open network. */
    class WifiNet(val ssid: String, val pass: String?)

    /** The recent log. [kernel] reads the kernel log, otherwise the app log. [level]: 0 everything, 1 warnings and errors, 2 errors only. */
    fun log(kernel: Boolean, level: Int): List<String> =
        if (kernel) Root.run("dmesg 2>/dev/null | tail -n 700")
        else when (level) {
            2 -> Root.run("logcat -d -v time -t 2500 '*:E' 2>/dev/null | tail -n 700")
            1 -> Root.run("logcat -d -v time -t 2500 '*:W' 2>/dev/null | tail -n 700")
            else -> Root.run("logcat -d -v time -t 700 2>/dev/null")
        }

    /** Wakelocks held right now, from the power service, each with the app that holds it. */
    fun wakeLocks(): List<Wake> {
        val raw = Root.run("dumpsys power 2>/dev/null")
        val names = HashMap<Int, String>()
        val pk = Regex("package:(\\S+)\\s+uid:(\\d+)")
        for (l in Root.run("pm list packages --uid 2>/dev/null")) {
            val m = pk.find(l) ?: continue
            val uid = m.groupValues[2].toIntOrNull() ?: continue
            if (!names.containsKey(uid)) names[uid] = m.groupValues[1]
        }
        val rx = Regex("^\\s*([A-Z_]*WAKE_LOCK)\\s+'([^']*)'.*?\\(uid=(\\d+)")
        val out = ArrayList<Wake>()
        var inBlock = false
        for (l in raw) {
            val t = l.trim()
            if (!inBlock) {
                if (t.startsWith("Wake Locks:")) inBlock = true
                continue
            }
            if (t.isEmpty() || t.contains("size=")) break
            val m = rx.find(l) ?: continue
            val uid = m.groupValues[3].toIntOrNull() ?: -1
            val who = names[uid] ?: (if (uid in 0..9999) "Android system" else "uid $uid")
            val kind = m.groupValues[1].removeSuffix("_WAKE_LOCK").lowercase().replace('_', ' ')
            out.add(Wake(kind, m.groupValues[2], who))
        }
        return out
    }

    private fun unxml(s: String): String =
        s.replace("&quot;", "\"").replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")

    private fun parseXml(text: String): List<WifiNet> {
        val out = ArrayList<WifiNet>()
        val block = Regex("<WifiConfiguration>(.*?)</WifiConfiguration>", RegexOption.DOT_MATCHES_ALL)
        val ssidRx = Regex("<string name=\"SSID\">(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
        val pskRx = Regex("<string name=\"PreSharedKey\">(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
        for (m in block.findAll(text)) {
            val b = m.groupValues[1]
            val ssid = ssidRx.find(b)?.groupValues?.get(1)?.let { unxml(it).trim().removeSurrounding("\"") } ?: continue
            val pass = pskRx.find(b)?.groupValues?.get(1)?.let { unxml(it).trim().removeSurrounding("\"") }
            out.add(WifiNet(ssid, pass))
        }
        return out
    }

    private fun parseConf(text: String): List<WifiNet> {
        val out = ArrayList<WifiNet>()
        val block = Regex("network=\\{(.*?)\\}", RegexOption.DOT_MATCHES_ALL)
        val ssidRx = Regex("\\bssid=\"(.*?)\"")
        val pskRx = Regex("\\bpsk=\"(.*?)\"")
        for (m in block.findAll(text)) {
            val b = m.groupValues[1]
            val ssid = ssidRx.find(b)?.groupValues?.get(1) ?: continue
            val pass = pskRx.find(b)?.groupValues?.get(1)
            out.add(WifiNet(ssid, pass))
        }
        return out
    }

    /** Saved networks. The place of the file depends on the Android version, so a fixed list of places is tried in turn. */
    fun wifiNetworks(): List<WifiNet> {
        val places = listOf(
            "/data/misc/apexdata/com.android.wifi/WifiConfigStore.xml",
            "/data/misc/wifi/WifiConfigStore.xml",
            "/data/misc/wifi/wpa_supplicant.conf",
            "/data/vendor/wifi/wpa/wpa_supplicant.conf"
        )
        for (p in places) {
            val text = Root.run("cat $p 2>/dev/null").joinToString("\n")
            if (text.isBlank()) continue
            val list = if (p.endsWith(".xml")) parseXml(text) else parseConf(text)
            if (list.isNotEmpty()) return list.distinctBy { it.ssid }.sortedBy { it.ssid.lowercase() }
        }
        return emptyList()
    }

    /** Words that find a screen besides its name. */
    val words: Map<P, String> = mapOf(
        P.LOGS to "logcat dmesg crash error debug bug kernel",
        P.WAKE to "wakelock awake drain sleep doze battery",
        P.WIFI to "wifi wi-fi password network key internet",
        P.CPU to "processor load cores usage",
        P.CPUCTRL to "governor frequency speed overclock performance",
        P.THERMAL to "heat temperature hot cool throttle",
        P.MEMORY to "ram free memory",
        P.SWAP to "zram swappiness swap",
        P.PROCESSES to "task kill running stop process",
        P.STORAGE to "space disk volume sd",
        P.DISPLAY to "dpi density animation refresh rate resolution",
        P.DEVICE to "model kernel build selinux rom version",
        P.HEALTH to "battery health cycles ufs emmc",
        P.BATTERY to "charge drain limit",
        P.POWER to "reboot shutdown recovery restart off",
        P.NOTIFY to "notification live",
        P.GAMES to "game fps boost",
        P.CALLS to "call phone banner",
        P.ISLAND to "dynamic island notch",
        P.SOUND to "volume audio music ringer",
        P.WIDGETS to "widget clock tile home screen doodle",
        P.LOOK to "theme colour color glass blur liquid dark light style",
        P.SETTINGS to "permissions backup about safety root",
        P.MANAGER to "apps list uninstall",
        P.APPREMOVE to "uninstall restore debloat remove",
        P.APPCLEAN to "cache data clear clean",
        P.LOCK to "pin pattern fingerprint password lock",
        P.HIDE to "hidden vault private",
        P.NETWORK to "firewall internet block data",
        P.USAGE to "limit screen time usage"
    )
}

private fun copyText(ctx: Context, label: String, text: String, sensitive: Boolean = false) {
    val clip = ClipData.newPlainText(label, text)
    if (sensitive) {
        val extras = PersistableBundle()
        extras.putBoolean("android.content.extra.IS_SENSITIVE", true)
        clip.description.extras = extras
    }
    ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
}

// ------------------------------------------------------------------------------ Logs

@Composable
private fun LogLine(s: String, kernel: Boolean) {
    val bad = if (kernel) s.contains("error", true) || s.contains("fail", true) else s.length > 20 && s[19] == 'E' || s.contains(" E/")
    val warn = if (kernel) s.contains("warn", true) else s.length > 20 && s[19] == 'W' || s.contains(" W/")
    val col: Color = if (bad) Danger else if (warn) Warn else TextLo
    Text(s, color = col, fontSize = 10.sp, lineHeight = 13.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.fillMaxWidth())
}

@Composable
fun LogsPage() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var source by remember { mutableIntStateOf(0) }
    var level by remember { mutableIntStateOf(1) }
    var query by remember { mutableStateOf("") }
    var lines by remember { mutableStateOf<List<String>?>(null) }
    var tick by remember { mutableIntStateOf(0) }

    LaunchedEffect(source, level, tick) {
        lines = null
        lines = withContext(Dispatchers.IO) { ToolsData.log(source == 1, level) }
    }
    val all = lines
    val q = query.trim()
    val shown = if (all == null) emptyList<String>() else (if (q.isEmpty()) all else all.filter { it.contains(q, ignoreCase = true) }).takeLast(400)

    Page("Logs", "What the system says, to find a crash or an error", GViolet, Icons.Outlined.Description) {
        item { Segmented(listOf("App log", "Kernel log"), source) { source = it } }
        if (source == 0) item { Segmented(listOf("Everything", "Warnings", "Errors"), level) { level = it } }
        item { SearchField(query, "Filter lines") { query = it } }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassButton(Icons.Outlined.Refresh, "Refresh") { tick++ }
                GlassButton(Icons.Outlined.ContentCopy, "Copy") {
                    copyText(ctx, "Ashutool log", shown.joinToString("\n"))
                    toast(ctx, "Copied ${shown.size} lines")
                }
                if (source == 0) GlassButton(Icons.Outlined.DeleteSweep, "Clear") {
                    scope.launch {
                        withContext(Dispatchers.IO) { Root.ok("logcat -c") }
                        tick++
                    }
                }
            }
        }
        if (all == null) item { Hint("Reading the log") }
        else if (shown.isEmpty()) item { Hint(if (all.isEmpty()) "Nothing to show. The log may be empty, or root is needed." else "No line matches the filter.") }
        else items(shown) { line -> LogLine(line, source == 1) }
    }
}

// -------------------------------------------------------------------------- Wakelocks

@Composable
fun WakePage() {
    var list by remember { mutableStateOf<List<ToolsData.Wake>?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(tick) { list = withContext(Dispatchers.IO) { ToolsData.wakeLocks() } }
    val l = list

    Page("Wakelocks", "What keeps the phone awake right now", GFire, Icons.Outlined.Bedtime) {
        item {
            Glass {
                SectionTitle("Held now", "A held wakelock stops deep sleep and drains the battery")
                InfoRow("Count", if (l == null) "Reading" else l.size.toString())
            }
        }
        item { GlassButton(Icons.Outlined.Refresh, "Refresh") { tick++ } }
        if (l != null && l.isEmpty()) item { Hint("Nothing holds the phone awake at this moment. That is good.") }
        if (l != null) items(l) { w -> ListRow(w.tag, w.who + "  \u00B7  " + w.kind) }
        item { Hint("If the same app shows up again and again, stop it in Apps, or limit its background use.") }
    }
}

// ---------------------------------------------------------------------- Wi-Fi passwords

@Composable
fun WifiPage() {
    val ctx = LocalContext.current
    var nets by remember { mutableStateOf<List<ToolsData.WifiNet>?>(null) }
    var revealed by remember { mutableStateOf(setOf<String>()) }
    var query by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { nets = withContext(Dispatchers.IO) { ToolsData.wifiNetworks() } }
    val l = nets

    Page("Wi-Fi passwords", "Saved networks, read from the system", GBlue, Icons.Outlined.Wifi) {
        item { Hint("Read with root and shown only on this screen. Nothing is saved or sent anywhere.") }
        if (l == null) item { Hint("Reading saved networks") }
        else if (l.isEmpty()) item { Hint("No saved network was found, or this phone keeps them where the app cannot read.") }
        else {
            item { SearchField(query, "Search networks") { query = it } }
            val q = query.trim()
            val f = if (q.isEmpty()) l else l.filter { it.ssid.contains(q, ignoreCase = true) }
            items(f) { n ->
                val pass = n.pass
                val visible = n.ssid in revealed
                val sub = if (pass == null) "Open network, no password" else if (visible) pass else "\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022   tap to show"
                val click: (() -> Unit)? = if (pass == null) null else { { revealed = if (visible) revealed - n.ssid else revealed + n.ssid } }
                ListRow(
                    n.ssid, sub, onClick = click,
                    leading = { GradIcon(Icons.Outlined.Wifi, GBlue, 36.dp) },
                    trailing = {
                        if (pass != null) GlassButton(Icons.Outlined.ContentCopy, "Copy") {
                            copyText(ctx, n.ssid, pass, true)
                            toast(ctx, "Password copied")
                        }
                    }
                )
            }
        }
    }
}

// ------------------------------------------------------------------------------- Search

@Composable
fun FindPage() {
    var q by remember { mutableStateOf("") }
    val t = q.trim().lowercase()
    val hits = HomeCfg.pinnable.filter { p -> p != P.FIND && (t.isEmpty() || p.label.lowercase().contains(t) || (ToolsData.words[p] ?: "").contains(t)) }

    Page("Search", "Find any screen or tool by name", GTeal, Icons.Outlined.Search) {
        item { SearchField(q, "Try: heat, wifi, volume, reboot") { q = it } }
        if (hits.isEmpty()) item { Hint("Nothing matches. Try another word.") }
        else items(hits) { p -> DoorRow(p, "In " + dockOf(p).label) }
    }
}
