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

import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/*
 * The Apps screens. Every job has a screen of its own: all apps with one page per app, remove and restore,
 * cache and data. Lock, hide and firewall are their own screens too, see PagesLock and Pages4.
 */

private fun fmtSize(b: Long): String = when {
    b < 0 -> "-"
    b >= 1073741824L -> "%.1f GB".format(b / 1073741824.0)
    b >= 1048576L -> "${b / 1048576L} MB"
    b >= 1024L -> "${b / 1024L} KB"
    else -> "$b B"
}

/** Cache and data size of one app, or -1 when the phone does not tell (it needs usage access). */
private fun sizeOf(ctx: Context, pkg: String): Pair<Long, Long> = try {
    val ssm = ctx.getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager
    @Suppress("DEPRECATION")
    val uuid = ctx.packageManager.getApplicationInfo(pkg, 0).storageUuid
    val st = ssm.queryStatsForPackage(uuid, pkg, android.os.Process.myUserHandle())
    st.cacheBytes to st.dataBytes
} catch (e: Exception) { -1L to -1L }

@Composable
private fun Pill(text: String, color: Color) {
    Text(
        text, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.14f)).padding(horizontal = 9.dp, vertical = 3.dp)
    )
}

@Composable
private fun ToolBtn(icon: ImageVector, label: String, modifier: Modifier, tint: Color = Accent, onClick: () -> Unit) {
    Glass(modifier, radius = 18.dp, pad = 12.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(label, color = TextHi, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}

// ----------------------------------------------------------------- all apps

@Composable
fun AppsListPage() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var apps by rememberApps()
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableIntStateOf(0) }
    var sel by remember { mutableStateOf<String?>(null) }
    val locked = remember(apps) { LockStore.locked(ctx) }
    BackHandler(enabled = sel != null) { sel = null }
    val cur = sel?.let { p -> apps?.firstOrNull { it.pkg == p } }
    LaunchedEffect(cur, apps) { if (sel != null && cur == null && apps != null) sel = null }
    if (cur != null) {
        AppDetail(cur, { sel = null }) { scope.launch { apps = withContext(Dispatchers.IO) { Apps.load(ctx) } } }
        return
    }
    val shown = remember(apps, query, filter, locked) {
        (apps ?: emptyList()).filter {
            (when (filter) { 0 -> !it.system; 1 -> it.system; 2 -> it.pkg in locked; else -> it.hidden }) &&
                (query.isBlank() || it.name.contains(query, true) || it.pkg.contains(query, true))
        }
    }
    Page("All apps", "${apps?.size ?: 0} installed. Tap one to manage it.", GTeal, Icons.Outlined.Apps) {
        item { SearchField(query) { query = it } }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Yours", filter == 0) { filter = 0 }
                Chip("System", filter == 1) { filter = 1 }
                Chip("Locked", filter == 2) { filter = 2 }
                Chip("Hidden", filter == 3) { filter = 3 }
            }
        }
        if (apps == null) item { Hint("Loading apps") }
        else if (shown.isEmpty()) item { Hint("No apps in this view.") }
        items(shown, key = { it.pkg }) { app ->
            ListRow(
                app.name, app.pkg, Modifier.animateItem(), onClick = { sel = app.pkg },
                leading = { AppIcon(app.pkg, 42.dp) },
                trailing = {
                    if (app.pkg in locked) Icon(Icons.Outlined.Lock, "Locked", tint = Accent, modifier = Modifier.size(16.dp))
                    if (app.hidden) Icon(Icons.Outlined.VisibilityOff, "Hidden", tint = TextLo, modifier = Modifier.padding(start = 6.dp).size(16.dp))
                    if (app.guarded) Icon(Icons.Outlined.Shield, "Protected", tint = TextLo, modifier = Modifier.padding(start = 6.dp).size(16.dp))
                }
            )
        }
    }
}

/** One app, with everything you can do to it. Every action has its own button, nothing is hidden in a long list. */
@Composable
private fun AppDetail(app: AppItem, back: () -> Unit, reload: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf<Triple<String, String, () -> Boolean>?>(null) }
    var locked by remember { mutableStateOf(app.pkg in LockStore.locked(ctx)) }
    var hideMode by remember { mutableIntStateOf(LockStore.hideModes(ctx)[app.pkg] ?: -1) }
    var net by remember { mutableIntStateOf(LockStore.netModes(ctx)[app.pkg] ?: 0) }
    var sizes by remember { mutableStateOf(-1L to -1L) }
    val info = remember(app.pkg) {
        try {
            @Suppress("DEPRECATION")
            val pi = ctx.packageManager.getPackageInfo(app.pkg, 0)
            val date = SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(pi.firstInstallTime))
            (pi.versionName ?: "-") to date
        } catch (e: Exception) { "-" to "-" }
    }
    LaunchedEffect(app.pkg) { sizes = withContext(Dispatchers.IO) { sizeOf(ctx, app.pkg) } }
    val protectedMsg = "This app is protected"

    fun run(okMsg: String, failMsg: String, after: () -> Unit = {}, f: () -> Boolean) {
        scope.launch {
            val r = withContext(Dispatchers.IO) { f() }
            toast(ctx, if (r) okMsg else failMsg)
            sizes = withContext(Dispatchers.IO) { sizeOf(ctx, app.pkg) }
            reload()
            if (r) after()
        }
    }

    Page(app.name, app.pkg, GTeal, Icons.Outlined.Apps, onBack = back) {
        item {
            Glass {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(app.pkg, 58.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(app.name, color = TextHi, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Version ${info.first}", color = TextLo, fontSize = 12.sp, maxLines = 1)
                        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Pill(if (app.system) "System" else "Yours", TextLo)
                            if (app.guarded) Pill("Protected", Warn)
                            if (locked) Pill("Locked", Accent)
                            if (hideMode == 0) Pill("Frozen", Warn)
                            if (hideMode == 1) Pill("Hidden", Warn)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                InfoRow("Installed", info.second)
                InfoRow("Cache", fmtSize(sizes.first))
                InfoRow("Data", fmtSize(sizes.second))
            }
        }
        item { GroupLabel("Do") }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ToolBtn(Icons.Outlined.OpenInBrowser, "Open", Modifier.weight(1f)) {
                    val i = ctx.packageManager.getLaunchIntentForPackage(app.pkg)
                    if (i != null) ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) else toast(ctx, "No launcher screen for this app")
                }
                ToolBtn(Icons.Outlined.Info, "App info", Modifier.weight(1f)) {
                    try {
                        ctx.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.pkg}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    } catch (e: Exception) { toast(ctx, "Could not open app info") }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ToolBtn(Icons.Outlined.Stop, "Force stop", Modifier.weight(1f), Warn) {
                    if (app.guarded) toast(ctx, protectedMsg)
                    else run("${app.name} stopped", "Could not stop app") { Apps.forceStop(ctx, app.pkg) }
                }
                ToolBtn(Icons.Outlined.CleaningServices, "Clear cache", Modifier.weight(1f)) {
                    run("Cache cleared", "Could not clear cache") { Apps.clearCache(ctx, app.pkg) }
                }
            }
        }
        item { GroupLabel("Protect") }
        item {
            SwitchRow(Icons.Outlined.Lock, GTeal, "App lock", "Ask for your PIN, pattern or fingerprint", locked) { on ->
                when {
                    !on -> { LockStore.setLocked(ctx, app.pkg, false); locked = false }
                    Safety.lockForbidden(ctx, app.pkg) -> toast(ctx, "This app cannot be locked")
                    !LockStore.hasCred(ctx) -> toast(ctx, "Set a PIN or pattern first, in Apps, App lock")
                    else -> { LockStore.setLocked(ctx, app.pkg, true); locked = true }
                }
            }
        }
        item {
            Glass {
                SectionTitle("Visibility", "Frozen apps are off, hidden apps open from the vault")
                Segmented(listOf("Visible", "Freeze", "Hide"), hideMode + 1) { i ->
                    if (app.guarded) toast(ctx, protectedMsg)
                    else scope.launch {
                        val ok = withContext(Dispatchers.IO) {
                            when (i) { 0 -> Apps.unhide(ctx, app.pkg); 1 -> Apps.hide(ctx, app.pkg, 0); else -> Apps.hide(ctx, app.pkg, 1) }
                        }
                        if (ok) hideMode = i - 1 else toast(ctx, "Could not change visibility")
                        reload()
                    }
                }
            }
        }
        item {
            Glass {
                SectionTitle("Network", "Block this app from the internet")
                Segmented(listOf("Allow", "No data", "No Wi-Fi", "Block"), net) { m ->
                    if (app.guarded) toast(ctx, protectedMsg)
                    else {
                        LockStore.setNetMode(ctx, app.pkg, m)
                        net = m
                        scope.launch(Dispatchers.IO) { Firewall.applyAll(ctx) }
                    }
                }
            }
        }
        item { GroupLabel("Danger zone") }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ToolBtn(Icons.Outlined.DeleteSweep, "Clear data", Modifier.weight(1f), Danger) {
                    if (app.guarded) toast(ctx, protectedMsg)
                    else confirm = Triple("Clear data", "Erase all data of ${app.name}? This cannot be undone.", { Apps.clearData(ctx, app.pkg) })
                }
                ToolBtn(Icons.Outlined.Delete, "Remove", Modifier.weight(1f), Danger) {
                    if (app.guarded) toast(ctx, protectedMsg)
                    else confirm = Triple(
                        "Remove app",
                        "Remove ${app.name} for the current user? A copy is saved first, so you can restore it from Remove and restore.",
                        { Apps.uninstall(ctx, app.pkg) }
                    )
                }
            }
        }
    }

    confirm?.let { (title, text, f) ->
        ConfirmDialog(title, text, title, true, onConfirm = {
            confirm = null
            run("$title done", "$title failed", after = { if (title == "Remove app") back() }) { f() }
        }, onDismiss = { confirm = null })
    }
}

// --------------------------------------------------------- remove and restore

@Composable
fun AppRemovePage() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var apps by rememberApps()
    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var system by remember { mutableStateOf(false) }
    var removed by remember { mutableStateOf(Apps.removedApps(ctx)) }
    var whyNot by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var confirm by remember { mutableStateOf<AppItem?>(null) }
    val shown = remember(apps, query, system) {
        (apps ?: emptyList()).filter {
            it.system == system && (query.isBlank() || it.name.contains(query, true) || it.pkg.contains(query, true))
        }
    }
    fun refresh() {
        scope.launch {
            removed = Apps.removedApps(ctx)
            apps = withContext(Dispatchers.IO) { Apps.load(ctx) }
        }
    }
    Page("Remove and restore", "A copy is saved first, so you can bring an app back", GTeal, Icons.Outlined.DeleteSweep) {
        item { Segmented(listOf("Remove", "Removed (${removed.size})"), tab) { tab = it } }
        if (tab == 0) {
            item { SearchField(query) { query = it } }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Yours", !system) { system = false }
                    Chip("System", system) { system = true }
                }
            }
            if (apps == null) item { Hint("Loading apps") }
            else if (shown.isEmpty()) item { Hint("No apps in this view.") }
            items(shown, key = { it.pkg }) { app ->
                ListRow(
                    app.name, app.pkg, Modifier.animateItem(),
                    leading = { AppIcon(app.pkg, 42.dp) },
                    trailing = {
                        if (app.guarded) Text("Protected", color = TextLo, fontSize = 11.sp)
                        else GlassButton(Icons.Outlined.Delete, "Remove", Danger) { confirm = app }
                    }
                )
            }
        } else {
            if (removed.isEmpty()) item { Glass { Hint("Nothing removed. Apps you remove here can be restored from this list.") } }
            items(removed, key = { it.first }) { (pkg, label) ->
                Glass(Modifier.animateItem(), radius = 18.dp, pad = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(label, color = TextHi, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(pkg, color = TextLo, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            whyNot[pkg]?.let { Text(it, color = Danger, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp)) }
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            GlassButton(Icons.Outlined.Restore, "Restore") {
                                scope.launch {
                                    val why = withContext(Dispatchers.IO) { Apps.restoreWhy(ctx, pkg) }
                                    if (why.isEmpty()) {
                                        whyNot = whyNot - pkg
                                        toast(ctx, "$label restored")
                                    } else {
                                        whyNot = whyNot + (pkg to why)
                                        toast(ctx, "Could not restore")
                                    }
                                    refresh()
                                }
                            }
                            if (whyNot.containsKey(pkg)) GlassButton(Icons.Outlined.Delete, "Forget", Danger) {
                                scope.launch {
                                    withContext(Dispatchers.IO) { Apps.forget(ctx, pkg) }
                                    whyNot = whyNot - pkg
                                    refresh()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    confirm?.let { app ->
        ConfirmDialog(
            "Remove app", "Remove ${app.name} for the current user? A copy of the app is saved first, so you can restore it from the Removed tab.",
            "Remove", true,
            onConfirm = {
                confirm = null
                scope.launch {
                    val r = withContext(Dispatchers.IO) { Apps.uninstall(ctx, app.pkg) }
                    toast(ctx, if (r) "${app.name} removed" else "Could not remove ${app.name}")
                    refresh()
                }
            },
            onDismiss = { confirm = null }
        )
    }
}

// ------------------------------------------------------------ cache and data

@Composable
fun AppCleanPage() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val apps by rememberApps()
    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var sizes by remember { mutableStateOf<Map<String, Pair<Long, Long>>>(emptyMap()) }
    var working by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<AppItem?>(null) }
    val user = remember(apps) { (apps ?: emptyList()).filter { !it.system } }
    fun measure() {
        scope.launch { sizes = withContext(Dispatchers.IO) { user.associate { it.pkg to sizeOf(ctx, it.pkg) } } }
    }
    LaunchedEffect(user) { if (user.isNotEmpty()) measure() }
    val totalCache = sizes.values.sumOf { maxOf(it.first, 0L) }
    val shown = remember(user, query, sizes, tab) {
        user.filter { query.isBlank() || it.name.contains(query, true) || it.pkg.contains(query, true) }
            .sortedByDescending { a -> val z = sizes[a.pkg]; (if (tab == 0) z?.first else z?.second) ?: -1L }
    }

    Page("Cache and data", "Free space by cleaning what apps keep", GTeal, Icons.Outlined.CleaningServices) {
        item {
            Glass {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (sizes.isEmpty()) "Measuring" else fmtSize(totalCache), color = TextHi, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        Text("of cache in your apps", color = TextLo, fontSize = 12.sp)
                    }
                    GradButton(if (working) "Cleaning" else "Clean all", GTeal, Icons.Outlined.CleaningServices) {
                        if (!working) scope.launch {
                            working = true
                            val n = withContext(Dispatchers.IO) { var c = 0; for (a in user) if (Apps.clearCache(ctx, a.pkg)) c++; c }
                            working = false
                            toast(ctx, "Cache cleared for $n apps")
                            measure()
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                GlassButton(Icons.Outlined.DeleteSweep, "Deep clean every app cache on the phone") {
                    if (!working) scope.launch {
                        working = true
                        val ok = withContext(Dispatchers.IO) { Root.ok("pm trim-caches 999G") }
                        working = false
                        toast(ctx, if (ok) "Deep clean done" else "Could not run the deep clean")
                        measure()
                    }
                }
            }
        }
        item { Segmented(listOf("Cache", "Data"), tab) { tab = it } }
        item { SearchField(query) { query = it } }
        if (apps == null) item { Hint("Loading apps") }
        else if (shown.isEmpty()) item { Hint("No apps here.") }
        items(shown, key = { it.pkg }) { app ->
            val z = sizes[app.pkg]
            ListRow(
                app.name, if (tab == 0) "Cache ${fmtSize(z?.first ?: -1L)}" else "Data ${fmtSize(z?.second ?: -1L)}", Modifier.animateItem(),
                leading = { AppIcon(app.pkg, 42.dp) },
                trailing = {
                    if (tab == 0) GlassButton(Icons.Outlined.CleaningServices, "Clear") {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { Apps.clearCache(ctx, app.pkg) }
                            toast(ctx, if (ok) "Cache cleared" else "Could not clear cache")
                            measure()
                        }
                    } else if (app.guarded) Text("Protected", color = TextLo, fontSize = 11.sp)
                    else GlassButton(Icons.Outlined.DeleteSweep, "Clear", Danger) { confirm = app }
                }
            )
        }
    }
    confirm?.let { app ->
        ConfirmDialog(
            "Clear data", "Erase all data of ${app.name}? Logins, settings and saved files of the app are lost. This cannot be undone.",
            "Clear data", true,
            onConfirm = {
                confirm = null
                scope.launch {
                    val ok = withContext(Dispatchers.IO) { Apps.clearData(ctx, app.pkg) }
                    toast(ctx, if (ok) "Data cleared" else "Could not clear data")
                    measure()
                }
            },
            onDismiss = { confirm = null }
        )
    }
}
