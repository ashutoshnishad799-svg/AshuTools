/*
 * Ashutool - root toolkit for custom ROMs
 * Copyright (C) 2026 Ashutosh Nishad
 * Telegram: @ashutosh_07x (https://t.me/ashutosh_07x)
 *
 * Free software under the GNU GPL v3.0 or later, with the attribution terms in NOTICE.
 * Keep this header and the author credit in every copy and modified version.
 */

package com.ashu.ashutool

import android.content.Intent
import android.graphics.Color as AColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Palette.load(this)
        applyBars(this)
        // Without root nobody grants this for us: on Android 13 and newer the live notification needs it to show at all
        if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 7)
        }
        NavRequest.take(intent)
        val modified = Integrity.tampered(this)
        setContent { AshuTheme { Aurora { if (modified) TamperedScreen() else AshuApp(P.HOME) } } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        NavRequest.take(intent)
    }

    override fun onStart() {
        super.onStart()
        Monitor.uiVisible = true
        Monitor.kick(this)
    }

    override fun onStop() {
        Monitor.uiVisible = false
        super.onStop()
    }
}

private fun applyBars(a: ComponentActivity) {
    val dark = Palette.cur.dark
    val style = if (dark) SystemBarStyle.dark(AColor.TRANSPARENT) else SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT)
    a.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
}

/** Every screen of the app. The first four are hubs: a list of the screens that belong together. */
enum class P(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Outlined.Home),
    APPS("Apps", Icons.Outlined.GridView),
    SYSTEM("System", Icons.Outlined.Speed),
    MORE("More", Icons.Outlined.MoreHoriz),
    FIND("Search", Icons.Outlined.Search),

    MANAGER("All apps", Icons.Outlined.Apps),
    APPREMOVE("Remove and restore", Icons.Outlined.DeleteSweep),
    APPCLEAN("Cache and data", Icons.Outlined.CleaningServices),
    LOCK("App lock", Icons.Outlined.Lock),
    HIDE("Hidden apps", Icons.Outlined.VisibilityOff),
    NETWORK("Firewall", Icons.Outlined.NetworkCheck),
    USAGE("Usage and limits", Icons.Outlined.QueryStats),

    CPU("CPU", Icons.Outlined.Memory),
    CPUCTRL("Speed and governor", Icons.Outlined.Tune),
    THERMAL("Heat", Icons.Outlined.Thermostat),
    MEMORY("Memory", Icons.Outlined.DeveloperBoard),
    SWAP("Swap and zRAM", Icons.Outlined.SwapVert),
    PROCESSES("Tasks", Icons.Outlined.Terminal),
    STORAGE("Storage", Icons.Outlined.SdStorage),
    DISPLAY("Display", Icons.Outlined.PhoneAndroid),
    DEVICE("Device", Icons.Outlined.Info),
    HEALTH("Device health", Icons.Outlined.HealthAndSafety),
    LOGS("Logs", Icons.Outlined.Description),
    WAKE("Wakelocks", Icons.Outlined.Bedtime),
    WIFI("Wi-Fi passwords", Icons.Outlined.Wifi),

    BATTERY("Battery", Icons.Outlined.BatteryChargingFull),
    POWER("Power menu", Icons.Outlined.PowerSettingsNew),
    NOTIFY("Live notification", Icons.Outlined.Notifications),

    GAMES("Games", Icons.Outlined.SportsEsports),
    CALLS("Calls", Icons.Outlined.Call),
    ISLAND("Dynamic Island", Icons.Outlined.BlurOn),
    SOUND("Volume", Icons.Outlined.MusicNote),
    WIDGETS("Widgets and tiles", Icons.Outlined.Widgets),

    EDITHOME("Customize home", Icons.Outlined.Dashboard),
    LOOK("Appearance", Icons.Outlined.Palette),
    SETTINGS("Settings", Icons.Outlined.Settings)
}

/** The five places of the bottom bar. */
enum class Dock(val label: String, val icon: ImageVector, val root: P) {
    HOME("Home", Icons.Outlined.Home, P.HOME),
    APPS("Apps", Icons.Outlined.GridView, P.APPS),
    SYSTEM("System", Icons.Outlined.Speed, P.SYSTEM),
    POWER("Battery", Icons.Outlined.BatteryChargingFull, P.BATTERY),
    MORE("More", Icons.Outlined.MoreHoriz, P.MORE)
}

fun dockOf(p: P): Dock = when (p) {
    P.HOME -> Dock.HOME
    P.APPS, P.MANAGER, P.APPREMOVE, P.APPCLEAN, P.LOCK, P.HIDE, P.NETWORK, P.USAGE -> Dock.APPS
    P.SYSTEM, P.CPU, P.CPUCTRL, P.THERMAL, P.MEMORY, P.SWAP, P.PROCESSES, P.STORAGE, P.DISPLAY, P.DEVICE, P.HEALTH, P.LOGS, P.WAKE, P.WIFI -> Dock.SYSTEM
    P.BATTERY, P.POWER, P.NOTIFY -> Dock.POWER
    else -> Dock.MORE
}

private class NavState(val p: P, val depth: Int) {
    override fun equals(other: Any?) = other is NavState && other.p == p && other.depth == depth
    override fun hashCode() = p.hashCode() * 31 + depth
}

@Composable
fun AshuApp(start: P) {
    val ctx = LocalContext.current
    var root by remember { mutableStateOf<Boolean?>(null) }
    val stack = remember { mutableStateListOf(start) }
    val page = stack.last()

    LaunchedEffect(Unit) {
        val ok = withContext(Dispatchers.IO) { Root.isGranted().also { if (it) Root.bootstrap(ctx) } }
        root = ok
        Monitor.start(ctx)
        if (ok) ContextCompat.startForegroundService(ctx, Intent(ctx, MonitorService::class.java))
    }
    LaunchedEffect(Palette.isDark) { (ctx as? ComponentActivity)?.let { applyBars(it) } }
    val sysDark = isSystemInDarkTheme()
    LaunchedEffect(sysDark) { Palette.systemDark = sysDark }

    val protect = LockStore.bool(ctx, "protect_self", true) && LockStore.hasCred(ctx)
    var authed by remember { mutableStateOf(false) }
    val act = ctx as? ComponentActivity
    DisposableEffect(act) {
        val obs = LifecycleEventObserver { _, ev -> if (ev == Lifecycle.Event.ON_STOP) authed = false }
        act?.lifecycle?.addObserver(obs)
        onDispose { act?.lifecycle?.removeObserver(obs) }
    }

    if (protect && !authed) {
        LockPanel(null, 0f, onOk = { authed = true }, onCancel = { act?.finish() }, title = "Ashutool")
        return
    }

    // What is on screen is recorded once, so the bars that float over it can show it blurred
    val layer = rememberGraphicsLayer()
    val backdrop = remember(layer) { Backdrop(layer) }
    var navPx by remember { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    val dens = LocalDensity.current

    /** From a hub: one screen deeper. */
    val open: (P) -> Unit = { p -> if (stack.last() != p) stack.add(p) }
    /** From the menu, a widget or the bottom bar: start over from the right place. */
    val jump: (P) -> Unit = { p ->
        val r = dockOf(p).root
        stack.clear()
        stack.add(r)
        if (p != r) stack.add(p)
    }
    val up: () -> Unit = remember { { if (stack.size > 1) stack.removeAt(stack.size - 1) } }

    LaunchedEffect(NavRequest.page) { NavRequest.page?.let { jump(it); NavRequest.page = null } }
    BackHandler(enabled = stack.size == 1 && stack[0] != P.HOME) { jump(P.HOME) }
    BackHandler(enabled = stack.size > 1) { up() }
    BackHandler(enabled = menu) { menu = false }

    CompositionLocalProvider(
        LocalMenu provides { menu = true },
        LocalNavPad provides with(dens) { navPx.toDp() },
        LocalUp provides (if (stack.size > 1) up else null),
        LocalGo provides open,
        LocalBackdrop provides backdrop
    ) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxSize()
                    .onGloballyPositioned { backdrop.pos = it.positionInRoot() }
                    .drawWithContent {
                        layer.record { this@drawWithContent.drawContent() }
                        drawLayer(layer)
                    }
            ) {
                AnimatedContent(
                    targetState = NavState(page, stack.size),
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        val dir = when {
                            targetState.depth != initialState.depth -> if (targetState.depth > initialState.depth) 1 else -1
                            else -> if (dockOf(targetState.p).ordinal >= dockOf(initialState.p).ordinal) 1 else -1
                        }
                        (slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it * dir / 6 } + fadeIn(tween(260))) togetherWith
                            (slideOutHorizontally(tween(260)) { -it * dir / 8 } + fadeOut(tween(160)))
                    },
                    label = "pages"
                ) { ns -> PageHost(ns.p, root) }
            }
            DockBar(dockOf(page), Modifier.align(Alignment.BottomCenter), { navPx = it }) { d -> jump(d.root) }
            SideMenu(menu, root, page, { p -> menu = false; jump(p) }, { menu = false })
        }
    }
}

@Composable
private fun PageHost(p: P, root: Boolean?) {
    when (p) {
        P.HOME -> HomePage(root)
        P.APPS -> AppsHub()
        P.SYSTEM -> SystemHub()
        P.MORE -> MoreHub()

        P.MANAGER -> AppsListPage()
        P.APPREMOVE -> AppRemovePage()
        P.APPCLEAN -> AppCleanPage()
        P.LOCK -> LockPage()
        P.HIDE -> HidePage()
        P.NETWORK -> NetworkPage()
        P.USAGE -> UsagePage()

        P.CPU -> CpuPage()
        P.CPUCTRL -> CpuControlPage()
        P.THERMAL -> ThermalPage()
        P.MEMORY -> MemoryPage()
        P.SWAP -> SwapPage()
        P.PROCESSES -> ProcessesPage()
        P.STORAGE -> StoragePage()
        P.DISPLAY -> DisplayPage()
        P.DEVICE -> DevicePage()
        P.HEALTH -> HealthPage()
        P.LOGS -> LogsPage()
        P.WAKE -> WakePage()
        P.WIFI -> WifiPage()
        P.FIND -> FindPage()

        P.BATTERY -> BatteryPage()
        P.POWER -> PowerPage()
        P.NOTIFY -> NotifyPage()

        P.GAMES -> GamesPage()
        P.CALLS -> CallsPage()
        P.ISLAND -> IslandPage()
        P.SOUND -> SoundPage()
        P.WIDGETS -> WidgetsPage()

        P.EDITHOME -> EditHomePage()
        P.LOOK -> LookPage()
        P.SETTINGS -> SettingsPage()
    }
}

/**
 * The floating bottom bar. Small and quiet: frosted glass over the page, one slim row. The place you are in is a soft pill
 * that carries its name, the other four are plain icons, so the bar stays low and never covers much of the page.
 */
@Composable
fun DockBar(selected: Dock, modifier: Modifier = Modifier, onHeight: (Int) -> Unit, onSelect: (Dock) -> Unit) {
    val shape = RoundedCornerShape(Palette.r(30.dp))
    Box(
        modifier.fillMaxWidth().onSizeChanged { onHeight(it.height) }.navigationBarsPadding()
            .padding(start = 22.dp, end = 22.dp, top = 6.dp, bottom = 8.dp)
    ) {
        Frost(Modifier.fillMaxWidth(), shape) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Dock.entries.forEach { d ->
                    val w by animateFloatAsState(if (d == selected) 2.3f else 1f, tween(280, easing = FastOutSlowInEasing), label = "dockW")
                    DockItem(d, d == selected, Modifier.weight(w)) { onSelect(d) }
                }
            }
        }
    }
}

@Composable
private fun DockItem(d: Dock, sel: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val vivid = Palette.cur.vivid
    val tone by animateColorAsState(if (sel) (if (vivid) TextHi else Accent) else TextLo, tween(220), label = "dockTone")
    val pill by animateColorAsState(
        if (sel) (if (vivid) Color.White.copy(alpha = 0.14f) else Accent.copy(alpha = 0.16f)) else Color.White.copy(alpha = 0f),
        tween(220), label = "dockPill"
    )
    val dockShape = RoundedCornerShape(Palette.r(24.dp))
    Row(
        modifier.bounceClick(onClick = onClick).clip(dockShape).background(pill)
            .then(if (sel && vivid) Modifier.border(1.dp, Color.White.copy(alpha = 0.22f), dockShape) else Modifier)
            .padding(vertical = 9.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(d.icon, d.label, tint = tone, modifier = Modifier.size(22.dp))
        if (sel) {
            Spacer(Modifier.width(6.dp))
            Text(d.label, color = tone, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}
